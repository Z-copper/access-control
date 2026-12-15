<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listViolations, type ViolationVo } from '@/api/violation'
import { ApiError } from '@/api/http'

const TYPE_LABEL: Record<string, string> = { NO_SHOW: '未到场' }
const STATUS_LABEL: Record<string, string> = { ACTIVE: '生效中', REVOKED: '已撤销' }
const loading = ref(false)
const rows = ref<ViolationVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10 })

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '加载失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listViolations({ page: query.page, pageSize: query.pageSize })
    rows.value = data.rows
    total.value = data.total
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    loading.value = false
  }
}
function onPage(value: number) {
  query.page = value
  load()
}

onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <el-alert type="info" :closable="false" class="block"
      title="仅显示本人违约记录；因门锁故障核实免责或管理员撤销的记录会保留并显示处理信息。" />
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column prop="id" label="编号" width="90" />
      <el-table-column prop="reservationId" label="预约 ID" width="100" />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">{{ TYPE_LABEL[row.type] ?? row.type }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ACTIVE' ? 'danger' : 'info'" size="small">
            {{ STATUS_LABEL[row.status] ?? row.status }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="发生时间" min-width="170">
        <template #default="{ row }">{{ row.occurredAt.slice(0, 19).replace('T', ' ') }}</template>
      </el-table-column>
      <el-table-column label="处理时间" min-width="170">
        <template #default="{ row }">{{ row.handledAt ? row.handledAt.slice(0, 19).replace('T', ' ') : '—' }}</template>
      </el-table-column>
      <el-table-column prop="handlingReason" label="处理说明" min-width="180" />
    </el-table>
    <div class="pagination">
      <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize" :total="total"
        layout="total, prev, pager, next" background @current-change="onPage" />
    </div>
  </el-card>
</template>

<style scoped>
.block { margin-bottom: 16px; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
