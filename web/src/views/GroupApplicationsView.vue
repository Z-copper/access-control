<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRooms, type RoomSummary } from '@/api/space'
import {
  listGroupApplications,
  createGroupApplication,
  updateGroupApplication,
  cancelGroupApplication,
  newIdempotencyKey,
  type GroupApplicationVo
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
const TIME_OPTIONS: string[] = (() => {
  const list: string[] = []
  for (let minutes = 6 * 60; minutes <= 22 * 60; minutes += 30) {
    list.push(`${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`)
  }
  return list
})()

const route = useRoute()
const loading = ref(false)
const rows = ref<GroupApplicationVo[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, status: '' })
const rooms = ref<RoomSummary[]>([])

const dialogVisible = ref(false)
const dialogLoading = ref(false)
const editingId = ref<string | null>(null)
const idemKey = ref('')
const form = reactive({
  roomId: null as number | null,
  groupName: '',
  eventName: '',
  expectedPeople: 2,
  date: '',
  start: '08:00',
  end: '09:00'
})

function dateStr(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function tomorrowStr(): string {
  const d = new Date()
  d.setDate(d.getDate() + 1)
  return dateStr(d)
}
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

async function loadRooms() {
  try {
    const data = await listRooms({ page: 1, pageSize: 100, roomType: 'ACTIVITY' })
    rooms.value = data.rows
  } catch (error) {
    ElMessage.error(errorText(error))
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

function openCreate() {
  editingId.value = null
  form.roomId = rooms.value.length > 0 ? Number(rooms.value[0].id) : null
  form.groupName = ''
  form.eventName = ''
  form.expectedPeople = 2
  form.date = tomorrowStr()
  form.start = '08:00'
  form.end = '09:00'
  idemKey.value = newIdempotencyKey()
  dialogVisible.value = true
}

function openEdit(row: GroupApplicationVo) {
  editingId.value = row.id
  form.roomId = Number(row.roomId)
  form.groupName = row.groupName
  form.eventName = row.eventName
  form.expectedPeople = row.expectedPeople
  form.date = row.startAt.slice(0, 10)
  form.start = row.startAt.slice(11, 16)
  form.end = row.endAt.slice(11, 16)
  idemKey.value = newIdempotencyKey()
  dialogVisible.value = true
}

async function submit() {
  if (!form.roomId) {
    ElMessage.warning('请选择活动室')
    return
  }
  if (!form.groupName.trim() || !form.eventName.trim()) {
    ElMessage.warning('请填写社团名称与活动名称')
    return
  }
  if (form.end <= form.start) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  dialogLoading.value = true
  try {
    const payload = {
      roomId: form.roomId,
      groupName: form.groupName.trim(),
      eventName: form.eventName.trim(),
      expectedPeople: form.expectedPeople,
      startAt: `${form.date}T${form.start}:00+08:00`,
      endAt: `${form.date}T${form.end}:00+08:00`
    }
    if (editingId.value) {
      await updateGroupApplication(editingId.value, payload, idemKey.value)
      ElMessage.success('申请已修改')
    } else {
      await createGroupApplication(payload, idemKey.value)
      ElMessage.success('申请已提交，等待管理员审核')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    dialogLoading.value = false
  }
}

async function cancel(row: GroupApplicationVo) {
  const withdraw = row.status === 'PENDING'
  const action = withdraw ? '撤回' : '取消'
  try {
    await ElMessageBox.confirm(
      `确定${action}申请「${row.groupName} · ${row.eventName}」吗？${withdraw ? '撤回后不再占次数。' : '会同时取消已生成的预约；超过取消截止时间后将无法取消。'}`,
      action + '申请', { type: 'warning', confirmButtonText: '确定' + action, cancelButtonText: '返回' })
  } catch {
    return
  }
  try {
    await cancelGroupApplication(row.id, withdraw ? '本人撤回' : '本人取消', newIdempotencyKey())
    ElMessage.success(withdraw ? '已撤回' : '已取消')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

onMounted(async () => {
  await loadRooms()
  await load()
  const roomId = Number(route.query.roomId)
  if (roomId) {
    openCreate()
    form.roomId = roomId
  }
})
</script>

<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px" @change="search">
          <el-option v-for="(label, key) in STATUS_LABEL" :key="key" :label="label" :value="key" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button type="success" @click="openCreate">新建申请</el-button>
        <el-text type="info" size="small">待审核不占房；审核通过后生成预约；按使用日每日最多 3 次，驳回/撤回/取消返还。</el-text>
      </div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="roomName" label="活动室" min-width="120" />
        <el-table-column prop="groupName" label="社团" min-width="120" />
        <el-table-column prop="eventName" label="活动" min-width="140" />
        <el-table-column prop="expectedPeople" label="人数" width="70" />
        <el-table-column label="时间" min-width="220">
          <template #default="{ row }">
            {{ row.startAt.slice(0, 16).replace('T', ' ') }} ~ {{ row.endAt.slice(11, 16) }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="STATUS_TAG[row.status] ?? 'info'" size="small">{{ STATUS_LABEL[row.status] ?? row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reviewComment" label="审核意见" min-width="140" />
        <el-table-column label="关联预约" width="100">
          <template #default="{ row }">{{ row.reservationId ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" v-if="row.status === 'PENDING'" @click="openEdit(row)">修改</el-button>
            <el-button link type="danger" v-if="row.status === 'PENDING' || row.status === 'APPROVED'"
              @click="cancel(row)">{{ row.status === 'PENDING' ? '撤回' : '取消' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" background
          @current-change="onPage" />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '修改活动室申请' : '新建活动室申请'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="活动室" required>
          <el-select v-model="form.roomId" placeholder="选择活动室" style="width: 100%">
            <el-option v-for="room in rooms" :key="room.id" :label="`${room.buildingName ?? ''} · ${room.roomName}（${room.capacity}人）`"
              :value="Number(room.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="社团名称" required>
          <el-input v-model="form.groupName" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="活动名称" required>
          <el-input v-model="form.eventName" maxlength="120" show-word-limit />
        </el-form-item>
        <el-form-item label="预计人数" required>
          <el-input-number v-model="form.expectedPeople" :min="1" :max="500" />
        </el-form-item>
        <el-form-item label="日期" required>
          <el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" :clearable="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-select v-model="form.start" style="width: 100%">
            <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-select v-model="form.end" style="width: 100%">
            <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-alert type="info" :closable="false"
          title="活动室可预约今天及之后 3 天内的时段；单次最长 4 小时；审核前可修改；每日最多 3 次。" />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="dialogLoading" @click="submit">{{ editingId ? '保存修改' : '提交申请' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
