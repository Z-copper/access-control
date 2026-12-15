<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listReviews, resolveReview, type ReviewVo } from '@/api/review'
import { newIdempotencyKey } from '@/api/reservation'
import { ApiError } from '@/api/http'

const STATUS_LABEL: Record<string, string> = { OPEN: '待核实', RESOLVED: '已处理' }
const REASON_LABEL: Record<string, string> = { LOCK_FAULT: '门锁故障', EPOCH_RESTART: '服务重启', RECEIPT_UNCERTAIN: '回执无法确认' }
const RESOLUTION_LABEL: Record<string, string> = {
  CHECKIN_CONFIRMED: '确认已签到', NO_SHOW: '核实未到场', EXEMPT: '故障免责'
}
const loading = ref(false)
const rows = ref<ReviewVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, status: '' })

const dialogVisible = ref(false)
const dialogLoading = ref(false)
const current = ref<ReviewVo | null>(null)
const form = reactive({ resolutionCode: 'CHECKIN_CONFIRMED', resolutionNote: '' })
const idemKey = ref('')

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listReviews({
      page: query.page, pageSize: query.pageSize, status: query.status || undefined
    })
    rows.value = data.rows
    total.value = data.total
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    loading.value = false
  }
}
function search() {
  query.page = 1
  load()
}
function onPage(value: number) {
  query.page = value
  load()
}

function openResolve(row: ReviewVo) {
  current.value = row
  form.resolutionCode = 'CHECKIN_CONFIRMED'
  form.resolutionNote = ''
  idemKey.value = newIdempotencyKey()
  dialogVisible.value = true
}

async function submit() {
  if (!form.resolutionNote.trim()) {
    ElMessage.warning('请填写处理说明')
    return
  }
  dialogLoading.value = true
  try {
    const result = await resolveReview(current.value!.reviewId,
      { resolutionCode: form.resolutionCode as 'CHECKIN_CONFIRMED' | 'NO_SHOW' | 'EXEMPT', resolutionNote: form.resolutionNote.trim() },
      idemKey.value)
    ElMessage.success(`已处理，预约状态为 ${result.reservationStatus}`)
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    dialogLoading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
          <el-option label="待核实" value="OPEN" />
          <el-option label="已处理" value="RESOLVED" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-text type="info" size="small">待核实预约由定时任务在门锁故障等不确定情形下生成；核实结果不会恢复已取消或已完成预约的密码。</el-text>
      </div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="reviewId" label="复核 ID" width="90" />
        <el-table-column prop="reservationId" label="预约 ID" width="90" />
        <el-table-column prop="roomName" label="房间" min-width="120" />
        <el-table-column label="原因" width="120">
          <template #default="{ row }">{{ REASON_LABEL[row.reasonCode] ?? row.reasonCode }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'OPEN' ? 'warning' : 'success'" size="small">{{ STATUS_LABEL[row.status] ?? row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开启时间" min-width="170">
          <template #default="{ row }">{{ row.openedAt.slice(0, 19).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="处理结果" width="120">
          <template #default="{ row }">{{ row.resolutionCode ? (RESOLUTION_LABEL[row.resolutionCode] ?? row.resolutionCode) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" v-if="row.status === 'OPEN'" @click="openResolve(row)">处理</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" background
          @current-change="onPage" />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" title="处理预约复核" width="480px">
      <el-alert type="warning" :closable="false" class="block"
        title="核实结果只作用于待核实（REVIEW）的预约；已取消、已完成或未到场的预约不会被恢复密码。" />
      <el-form label-width="100px" class="block">
        <el-form-item label="预约 ID">
          <el-text>{{ current?.reservationId }}（{{ current?.roomName }}）</el-text>
        </el-form-item>
        <el-form-item label="处理结果" required>
          <el-select v-model="form.resolutionCode" style="width: 100%">
            <el-option label="确认已签到（恢复为使用中）" value="CHECKIN_CONFIRMED" />
            <el-option label="核实未到场（记违约）" value="NO_SHOW" />
            <el-option label="故障免责（取消预约、不记违约）" value="EXEMPT" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理说明" required>
          <el-input v-model="form.resolutionNote" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="dialogLoading" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
.block { margin-bottom: 12px; }
</style>
