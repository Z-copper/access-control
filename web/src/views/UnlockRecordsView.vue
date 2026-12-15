<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listUnlockRecords, type UnlockRecordVo } from '@/api/access'
import { ApiError } from '@/api/http'

const EVENT_LABEL: Record<string, string> = { RECEIPT: '开锁回执' }
const OUTCOME_LABEL: Record<string, string> = {
  SUCCESS: '成功', FAILED: '失败', EXPIRED: '已过期', REVOKED: '已撤销', DENIED: '已拒绝'
}
const OUTCOME_TAG: Record<string, 'success' | 'danger' | 'info' | 'warning'> = {
  SUCCESS: 'success', FAILED: 'danger', EXPIRED: 'info', REVOKED: 'info', DENIED: 'warning'
}

const loading = ref(false)
const rows = ref<UnlockRecordVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, reservationId: '' })

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '加载失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listUnlockRecords({
      page: query.page, pageSize: query.pageSize,
      reservationId: query.reservationId.trim() || undefined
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

onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-input v-model="query.reservationId" placeholder="按预约 ID 过滤（可选）" clearable style="width: 240px"
        @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
      <el-text type="info" size="small">学生仅可见本人预约；房间管理员仅见所辖楼栋；记录不含密码与设备凭证。</el-text>
    </div>
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="requestId" label="请求编号" min-width="180" />
      <el-table-column prop="roomId" label="房间 ID" width="100" />
      <el-table-column label="事件" width="120">
        <template #default="{ row }">{{ EVENT_LABEL[row.eventType] ?? row.eventType }}</template>
      </el-table-column>
      <el-table-column label="结果" width="100">
        <template #default="{ row }">
          <el-tag :type="OUTCOME_TAG[row.outcome] ?? 'info'" size="small">
            {{ OUTCOME_LABEL[row.outcome] ?? row.outcome }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="发生时间" min-width="180">
        <template #default="{ row }">{{ row.occurredAt.slice(0, 19).replace('T', ' ') }}</template>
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
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
