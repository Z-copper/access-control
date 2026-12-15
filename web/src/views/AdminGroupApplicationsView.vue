<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listGroupApplications, reviewGroupApplication, newIdempotencyKey, type GroupApplicationVo
} from '@/api/group'
import { ApiError } from '@/api/http'

const STATUS_LABEL: Record<string, string> = {
  PENDING: '待审核', APPROVED: '已通过', REJECTED: '已驳回',
  WITHDRAWN: '已撤回', CANCELLED: '已取消', COMPLETED: '已完成'
}
const STATUS_TAG: Record<string, 'success' | 'primary' | 'info' | 'warning' | 'danger'> = {
  PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger',
  WITHDRAWN: 'info', CANCELLED: 'info', COMPLETED: 'success'
}
const loading = ref(false)
const rows = ref<GroupApplicationVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, status: '' })

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listGroupApplications({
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

async function approve(row: GroupApplicationVo) {
  try {
    await ElMessageBox.confirm(
      `确定通过「${row.applicantName ?? ''}」的申请「${row.groupName} · ${row.eventName}」吗？通过时会再次校验时间、容量、资源与冲突，并生成预约。`,
      '通过申请', { type: 'success', confirmButtonText: '确认通过', cancelButtonText: '返回' })
  } catch {
    return
  }
  try {
    const result = await reviewGroupApplication(row.id, { decision: 'APPROVE' }, newIdempotencyKey())
    ElMessage.success('已通过' + (result.reservationId ? `，已生成预约 ${result.reservationId}` : ''))
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

async function reject(row: GroupApplicationVo) {
  let comment = ''
  try {
    const result = await ElMessageBox.prompt('请填写驳回原因（必填，最多 500 字）', '驳回申请', {
      confirmButtonText: '确认驳回', cancelButtonText: '返回',
      inputType: 'textarea',
      inputValidator: (value) => (value && value.trim().length > 0 ? true : '驳回必须填写原因')
    })
    comment = result.value
  } catch {
    return
  }
  try {
    await reviewGroupApplication(row.id, { decision: 'REJECT', comment: comment.trim() }, newIdempotencyKey())
    ElMessage.success('已驳回')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
        <el-option v-for="(label, key) in STATUS_LABEL" :key="key" :label="label" :value="key" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-text type="info" size="small">仅显示所辖楼栋的申请；驳回必须填写原因；同一申请只能审核一次。</el-text>
    </div>
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="applicantName" label="申请人" min-width="110" />
      <el-table-column prop="roomName" label="活动室" min-width="110" />
      <el-table-column prop="groupName" label="社团" min-width="110" />
      <el-table-column prop="eventName" label="活动" min-width="140" />
      <el-table-column prop="expectedPeople" label="人数" width="70" />
      <el-table-column label="时间" min-width="210">
        <template #default="{ row }">
          {{ row.startAt.slice(0, 16).replace('T', ' ') }} ~ {{ row.endAt.slice(11, 16) }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="STATUS_TAG[row.status] ?? 'info'" size="small">{{ STATUS_LABEL[row.status] ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reviewComment" label="审核意见" min-width="130" />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <template v-if="row.status === 'PENDING'">
            <el-button link type="success" @click="approve(row)">通过</el-button>
            <el-button link type="danger" @click="reject(row)">驳回</el-button>
          </template>
          <el-text v-else type="info" size="small">已处理</el-text>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination">
      <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize" :total="total"
        layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" background
        @current-change="onPage" />
    </div>
  </el-card>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
