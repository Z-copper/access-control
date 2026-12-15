<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listNotifications, markNotificationRead, type NotificationVo } from '@/api/notification'
import { newIdempotencyKey } from '@/api/reservation'
import { ApiError } from '@/api/http'

const TYPE_LABEL: Record<string, string> = { PASSWORD_RESET: '密码重置', SYSTEM: '系统消息' }
const loading = ref(false)
const rows = ref<NotificationVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10 })

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listNotifications({ page: query.page, pageSize: query.pageSize })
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

async function markRead(row: NotificationVo) {
  try {
    await markNotificationRead(row.id, newIdempotencyKey())
    ElMessage.success('已标记为已读')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

onMounted(load)
</script>

<template>
  <el-card shadow="never">
    <el-alert type="info" :closable="false" class="block"
      title="仅显示本人的站内通知；通知正文不会包含开门密码。" />
    <el-table :data="rows" v-loading="loading" border stripe>
      <el-table-column label="类型" width="110">
        <template #default="{ row }">{{ TYPE_LABEL[row.messageType] ?? row.messageType }}</template>
      </el-table-column>
      <el-table-column prop="messageText" label="内容" min-width="320" />
      <el-table-column label="时间" min-width="170">
        <template #default="{ row }">{{ row.createdAt.slice(0, 19).replace('T', ' ') }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.readAt ? 'info' : 'warning'" size="small">{{ row.readAt ? '已读' : '未读' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" v-if="!row.readAt" @click="markRead(row)">标记已读</el-button>
        </template>
      </el-table-column>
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
