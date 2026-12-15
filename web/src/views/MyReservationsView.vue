<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listReservations,
  cancelReservation,
  getReservationPassword,
  finishReservation,
  newIdempotencyKey,
  type ReservationVo
} from '@/api/reservation'
import { ApiError } from '@/api/http'

const STATUS_LABEL: Record<string, string> = {
  PENDING: '待使用', IN_USE: '使用中', COMPLETED: '已完成',
  CANCELLED: '已取消', NO_SHOW: '未到场', REVIEW: '待核实'
}
const STATUS_TAG: Record<string, 'success' | 'primary' | 'info' | 'warning' | 'danger'> = {
  PENDING: 'success', IN_USE: 'primary', COMPLETED: 'info', CANCELLED: 'info', NO_SHOW: 'danger', REVIEW: 'warning'
}

const loading = ref(false)
const rows = ref<ReservationVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, status: '' })

const passwordVisible = ref(false)
const passwordLoading = ref(false)
const passwordData = ref<{ password: string; validFrom: string; validUntil: string } | null>(null)
const passwordTarget = ref<ReservationVo | null>(null)

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message + (error.traceId ? `（traceId：${error.traceId}）` : '')
    : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listReservations({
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

async function search() {
  query.page = 1
  await load()
}

function onPage(value: number) {
  query.page = value
  load()
}

async function openPassword(row: ReservationVo) {
  passwordTarget.value = row
  passwordData.value = null
  passwordVisible.value = true
  passwordLoading.value = true
  try {
    passwordData.value = await getReservationPassword(row.id)
  } catch (error) {
    ElMessage.error(errorText(error))
    passwordVisible.value = false
  } finally {
    passwordLoading.value = false
  }
}

async function cancel(row: ReservationVo) {
  try {
    await ElMessageBox.confirm(`确定取消预约「${row.roomName ?? ''} ${row.startAt.slice(0, 16).replace('T', ' ')}」吗？`,
      '取消预约', { type: 'warning', confirmButtonText: '确定取消', cancelButtonText: '返回' })
  } catch {
    return
  }
  try {
    await cancelReservation(row.id, '本人取消', newIdempotencyKey())
    ElMessage.success('预约已取消')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

async function finish(row: ReservationVo) {
  try {
    await ElMessageBox.confirm(
      `确定提前结束「${row.roomName ?? ''}」的使用吗？结束后密码立即失效，释放边界按 30 分钟向上取整记录。`,
      '提前结束', { type: 'warning', confirmButtonText: '确认结束', cancelButtonText: '返回' })
  } catch {
    return
  }
  try {
    await finishReservation(row.id)
    ElMessage.success('已结束使用')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

onMounted(load)
</script>

<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px" @change="search">
          <el-option v-for="(label, key) in STATUS_LABEL" :key="key" :label="label" :value="key" />
        </el-select>
        <el-button type="primary" @click="search">刷新</el-button>
        <el-text type="info" size="small">仅显示本人预约；密码请在有效期内查看。</el-text>
      </div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="roomName" label="房间" min-width="140" />
        <el-table-column label="开始" min-width="160">
          <template #default="{ row }">{{ row.startAt.slice(0, 16).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="结束" min-width="160">
          <template #default="{ row }">{{ row.plannedEndAt.slice(0, 16).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="STATUS_TAG[row.status] ?? 'info'" size="small">{{ STATUS_LABEL[row.status] ?? row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="取消截止" min-width="160">
          <template #default="{ row }">{{ row.cancelDeadlineAt.slice(0, 16).replace('T', ' ') }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" v-if="row.status === 'PENDING' || row.status === 'IN_USE'"
              @click="openPassword(row)">查看密码</el-button>
            <el-button link type="warning" v-if="row.status === 'IN_USE'" @click="finish(row)">提前结束</el-button>
            <el-button link type="danger" v-if="row.status === 'PENDING'" @click="cancel(row)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" background
          @current-change="onPage" />
      </div>
    </el-card>

    <el-dialog v-model="passwordVisible" :title="`预约密码：${passwordTarget?.roomName ?? ''}`" width="420px">
      <div v-loading="passwordLoading">
        <template v-if="passwordData">
          <div class="password">{{ passwordData.password }}</div>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="生效时间">{{ passwordData.validFrom.slice(0, 16).replace('T', ' ') }}</el-descriptions-item>
            <el-descriptions-item label="失效时间">{{ passwordData.validUntil.slice(0, 16).replace('T', ' ') }}</el-descriptions-item>
          </el-descriptions>
          <el-alert type="warning" :closable="false" class="block"
            title="密码仅供本人使用，请勿告知他人；取消、提前结束或到期后立即失效。" />
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
.password { font-size: 30px; letter-spacing: 6px; font-weight: 600; text-align: center; margin: 8px 0 16px; }
.block { margin-top: 12px; }
</style>
