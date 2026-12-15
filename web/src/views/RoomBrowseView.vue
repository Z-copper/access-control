<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listRooms, getSchedule, type RoomSummary, type Schedule, type SlotItem } from '@/api/space'
import { createReservation, newIdempotencyKey } from '@/api/reservation'
import { ApiError } from '@/api/http'

const REASON_LABEL: Record<string, string> = {
  PAST: '已过去',
  BUILDING_DISABLED: '楼栋停用',
  ROOM_UNAVAILABLE: '房间不可用',
  LOCK_UNAVAILABLE: '门锁异常或停用',
  EXCEPTION_CLOSED: '临时关闭',
  OCCUPIED: '已被预约',
  NO_OPEN_HOURS: '未开放'
}
const TYPE_LABEL: Record<string, string> = { STUDY: '自习间', ACTIVITY: '活动室' }
const STATUS_LABEL: Record<string, string> = { OPEN: '开放', CLOSED: '关闭', MAINTENANCE: '维护' }
const TIME_OPTIONS: string[] = (() => {
  const list: string[] = []
  for (let minutes = 6 * 60; minutes <= 22 * 60; minutes += 30) {
    list.push(`${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`)
  }
  return list
})()

const router = useRouter()
const loading = ref(false)
const rooms = ref<RoomSummary[]>([])
const keyword = ref('')
const roomType = ref('')
const selected = ref<RoomSummary | null>(null)
const date = ref(todayString())
const schedule = ref<Schedule | null>(null)
const scheduleLoading = ref(false)

const bookingVisible = ref(false)
const bookingLoading = ref(false)
const bookingRoom = ref<RoomSummary | null>(null)
const bookingDate = ref(tomorrowString())
const bookingStart = ref('08:00')
const bookingEnd = ref('09:00')
const bookingKey = ref('')

function formatDate(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function todayString(): string { return formatDate(new Date()) }
function tomorrowString(): string {
  const d = new Date()
  d.setDate(d.getDate() + 1)
  return formatDate(d)
}

const filteredRooms = computed(() => {
  const key = keyword.value.trim().toLowerCase()
  if (!key) return rooms.value
  return rooms.value.filter((room) =>
    room.roomName.toLowerCase().includes(key) || room.roomCode.toLowerCase().includes(key)
    || (room.buildingName ?? '').toLowerCase().includes(key))
})

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function loadRooms() {
  loading.value = true
  try {
    const data = await listRooms({ page: 1, pageSize: 100, roomType: roomType.value || undefined })
    rooms.value = data.rows
    const current = selected.value
    const stillExists = current && data.rows.some((room) => room.id === current.id)
    if (!stillExists) {
      selected.value = data.rows[0] ?? null
      schedule.value = null
      if (selected.value) {
        await loadSchedule()
      }
    }
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    loading.value = false
  }
}

async function loadSchedule() {
  if (!selected.value) return
  scheduleLoading.value = true
  try {
    schedule.value = await getSchedule(selected.value.id, date.value)
  } catch (error) {
    ElMessage.error(errorText(error))
    schedule.value = null
  } finally {
    scheduleLoading.value = false
  }
}

async function chooseRoom(room: RoomSummary) {
  selected.value = room
  await loadSchedule()
}

function openBooking(room: RoomSummary) {
  if (room.roomType !== 'STUDY') {
    router.push({ path: '/group-applications', query: { roomId: room.id } })
    return
  }
  if (room.status !== 'OPEN') {
    ElMessage.warning('该房间当前不可预约')
    return
  }
  bookingRoom.value = room
  bookingDate.value = tomorrowString()
  bookingStart.value = '08:00'
  bookingEnd.value = '09:00'
  bookingKey.value = newIdempotencyKey()
  bookingVisible.value = true
}

async function submitBooking() {
  if (!bookingRoom.value) return
  if (bookingEnd.value <= bookingStart.value) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return
  }
  bookingLoading.value = true
  try {
    await createReservation({
      roomId: Number(bookingRoom.value.id),
      startAt: `${bookingDate.value}T${bookingStart.value}:00+08:00`,
      endAt: `${bookingDate.value}T${bookingEnd.value}:00+08:00`
    }, bookingKey.value)
    ElMessage.success('预约成功，可在“我的预约”查看密码')
    bookingVisible.value = false
    await router.push('/my-reservations')
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    bookingLoading.value = false
  }
}

function slotText(slot: SlotItem): string {
  return `${slot.startAt.slice(11, 16)}-${slot.endAt.slice(11, 16)}`
}

function slotLabel(slot: SlotItem): string {
  return slot.available ? '可预约' : (REASON_LABEL[slot.reasonCode ?? ''] ?? '不可用')
}

onMounted(loadRooms)
</script>

<template>
  <div>
    <el-card shadow="never" class="block">
      <div class="toolbar">
        <el-input v-model="keyword" placeholder="按房间名、编号或楼栋筛选" clearable class="search-input" />
        <el-select v-model="roomType" placeholder="全部类型" clearable class="type-select" @change="loadRooms">
          <el-option label="自习间" value="STUDY" />
          <el-option label="活动室" value="ACTIVITY" />
        </el-select>
        <el-button type="primary" @click="loadRooms">查询</el-button>
      </div>
      <el-table :data="filteredRooms" v-loading="loading" border stripe>
        <el-table-column prop="buildingName" label="楼栋" min-width="110" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ TYPE_LABEL[row.roomType] ?? row.roomType }}</template>
        </el-table-column>
        <el-table-column prop="roomCode" label="编号" min-width="120" />
        <el-table-column prop="roomName" label="名称" min-width="140" />
        <el-table-column prop="capacity" label="容量" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'OPEN' ? 'success' : 'info'" size="small">
              {{ STATUS_LABEL[row.status] ?? row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="chooseRoom(row)">查看时段</el-button>
            <el-button link type="primary" @click="openBooking(row)">预约</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="selected" shadow="never">
      <template #header>
        <div class="card-header">
          <span>{{ selected.buildingName }} · {{ selected.roomName }}（{{ selected.roomCode }}）时段看板</span>
          <div class="date-picker">
            <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" placeholder="选择日期"
              :clearable="false" @change="loadSchedule" />
          </div>
        </div>
      </template>
      <div v-loading="scheduleLoading">
        <el-alert type="info" :closable="false" class="block"
          title="规则：每天 22:00 至次日 06:00 房间不可使用；时段按 30 分钟划分，必须被开放规则或临时开放例外完整覆盖。" />
        <div class="slots">
          <el-tooltip v-for="slot in schedule?.slots ?? []" :key="slot.startAt"
            :content="slotLabel(slot)" placement="top">
            <el-tag class="slot" :type="slot.available ? 'success' : 'info'" effect="light" size="large">
              <div class="slot-time">{{ slotText(slot) }}</div>
              <div class="slot-state">{{ slot.available ? '可预约' : (REASON_LABEL[slot.reasonCode ?? ''] ?? '不可用') }}</div>
            </el-tag>
          </el-tooltip>
        </div>
      </div>
    </el-card>
    <el-empty v-else description="选择一个房间查看当日时段" />

    <el-dialog v-model="bookingVisible" :title="`预约：${bookingRoom?.buildingName ?? ''} · ${bookingRoom?.roomName ?? ''}`" width="460px">
      <el-form label-width="90px">
        <el-form-item label="日期" required>
          <el-date-picker v-model="bookingDate" type="date" value-format="YYYY-MM-DD" :clearable="false"
            placeholder="选择日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-select v-model="bookingStart" style="width: 100%">
            <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-select v-model="bookingEnd" style="width: 100%">
            <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-alert type="info" :closable="false"
          title="自习间可预约今天和明天，粒度 30 分钟、单次最长 4 小时、每日最多 3 次；开始时间不得早于当前时间。" />
      </el-form>
      <template #footer>
        <el-button @click="bookingVisible = false">取消</el-button>
        <el-button type="primary" :loading="bookingLoading" @click="submitBooking">确认预约</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.block { margin-bottom: 16px; }
.toolbar { display: flex; gap: 8px; align-items: center; margin-bottom: 16px; }
.search-input { width: 260px; }
.type-select { width: 160px; }
.card-header { display: flex; align-items: center; justify-content: space-between; }
.slots { display: flex; flex-wrap: wrap; gap: 8px; }
.slot { height: auto; padding: 6px 10px; }
.slot-time, .slot-state { line-height: 1.4; }
</style>
