<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listRooms, getSchedule, type RoomSummary, type Schedule, type SlotItem } from '@/api/space'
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

const loading = ref(false)
const rooms = ref<RoomSummary[]>([])
const keyword = ref('')
const roomType = ref('')
const selected = ref<RoomSummary | null>(null)
const date = ref(todayString())
const schedule = ref<Schedule | null>(null)
const scheduleLoading = ref(false)

function todayString(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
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
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="chooseRoom(row)">查看时段</el-button>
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
