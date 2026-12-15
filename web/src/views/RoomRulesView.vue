<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listRooms,
  getOpeningRules,
  replaceOpeningRules,
  listExceptions,
  createException,
  revokeException,
  type RoomSummary,
  type RuleItem,
  type ExceptionItem
} from '@/api/space'
import { ApiError } from '@/api/http'

const WEEKDAYS = [
  { value: 1, label: '周一' }, { value: 2, label: '周二' }, { value: 3, label: '周三' },
  { value: 4, label: '周四' }, { value: 5, label: '周五' }, { value: 6, label: '周六' },
  { value: 7, label: '周日' }
]
const TIME_OPTIONS = (() => {
  const options: string[] = []
  for (let minutes = 0; minutes < 24 * 60; minutes += 30) {
    options.push(`${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`)
  }
  return options
})()

const rooms = ref<RoomSummary[]>([])
const roomId = ref<number | undefined>(undefined)
const rules = ref<RuleItem[]>([])
const rulesLoading = ref(false)
const rulesSaving = ref(false)

const exceptions = ref<ExceptionItem[]>([])
const exceptionsTotal = ref(0)
const exceptionPage = ref(1)
const exceptionPageSize = ref(10)
const filterFrom = ref('')
const filterTo = ref('')

const dialogVisible = ref(false)
const dialogSaving = ref(false)
const form = reactive({
  type: 'CLOSED' as 'OPEN' | 'CLOSED',
  range: [] as string[],
  reason: ''
})

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function loadRooms() {
  try {
    const data = await listRooms({ page: 1, pageSize: 100 })
    rooms.value = data.rows
    if (!roomId.value && data.rows.length) {
      roomId.value = Number(data.rows[0].id)
    }
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

async function loadRules() {
  if (!roomId.value) return
  rulesLoading.value = true
  try {
    const data = await getOpeningRules(String(roomId.value))
    rules.value = data.rules.map((rule) => ({
      weekday: rule.weekday,
      startTime: rule.startTime.slice(0, 5),
      endTime: rule.endTime.slice(0, 5),
      status: rule.status
    }))
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    rulesLoading.value = false
  }
}

async function loadExceptions() {
  if (!roomId.value) return
  try {
    const data = await listExceptions(String(roomId.value), {
      page: exceptionPage.value,
      pageSize: exceptionPageSize.value,
      from: filterFrom.value || undefined,
      to: filterTo.value || undefined
    })
    exceptions.value = data.rows
    exceptionsTotal.value = data.total
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

async function onRoomChange() {
  exceptionPage.value = 1
  await Promise.all([loadRules(), loadExceptions()])
}

function addRule() {
  rules.value.push({ weekday: 1, startTime: '08:00', endTime: '12:00', status: 'ENABLED' })
}

function removeRule(index: number) {
  rules.value.splice(index, 1)
}

async function saveRules() {
  if (!roomId.value) return
  rulesSaving.value = true
  try {
    const payload: RuleItem[] = rules.value.map((rule) => ({
      weekday: rule.weekday,
      startTime: rule.startTime,
      endTime: rule.endTime,
      status: rule.status
    }))
    const data = await replaceOpeningRules(String(roomId.value), payload)
    rules.value = data.rules.map((rule) => ({
      weekday: rule.weekday,
      startTime: rule.startTime.slice(0, 5),
      endTime: rule.endTime.slice(0, 5),
      status: rule.status
    }))
    ElMessage.success('开放规则已保存（按完整集合替换）')
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    rulesSaving.value = false
  }
}

function openCreate() {
  form.type = 'CLOSED'
  form.range = []
  form.reason = ''
  dialogVisible.value = true
}

async function submitException() {
  if (!roomId.value) return
  if (form.range.length !== 2) {
    ElMessage.warning('请选择例外起止时间')
    return
  }
  if (!form.reason.trim()) {
    ElMessage.warning('请填写原因')
    return
  }
  dialogSaving.value = true
  try {
    await createException(String(roomId.value), {
      startAt: form.range[0],
      endAt: form.range[1],
      type: form.type,
      reason: form.reason.trim()
    })
    ElMessage.success('例外已新建')
    dialogVisible.value = false
    await loadExceptions()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    dialogSaving.value = false
  }
}

async function revoke(row: ExceptionItem) {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt('请输入撤销原因', '撤销例外', {
      confirmButtonText: '撤销', cancelButtonText: '取消',
      inputValidator: (value) => (value && value.trim() ? true : '撤销原因不能为空')
    })
    reason = (result as { value: string }).value
  } catch {
    return
  }
  try {
    await revokeException(row.id, reason.trim())
    ElMessage.success('例外已撤销')
    await loadExceptions()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

async function searchExceptions() {
  exceptionPage.value = 1
  await loadExceptions()
}

function onExceptionPage(value: number) {
  exceptionPage.value = value
  loadExceptions()
}

onMounted(async () => {
  await loadRooms()
  await onRoomChange()
})
</script>

<template>
  <div>
    <el-card shadow="never" class="block">
      <template #header>
        <div class="card-header">
          <span>开放规则与例外</span>
          <el-select v-model="roomId" placeholder="选择房间" style="width: 280px" @change="onRoomChange">
            <el-option v-for="room in rooms" :key="room.id"
              :label="`${room.buildingName ?? ''} · ${room.roomName}（${room.roomCode}）`" :value="Number(room.id)" />
          </el-select>
        </div>
      </template>
      <el-alert type="info" :closable="false" class="block"
        title="开放规则按星期配置，不得与校园休息时间（22:00—次日06:00）重叠；同一星期启用规则不得重叠。保存为按完整集合替换。" />
      <el-table :data="rules" v-loading="rulesLoading" border>
        <el-table-column label="星期" width="130">
          <template #default="{ row }">
            <el-select v-model="row.weekday" style="width: 100px">
              <el-option v-for="w in WEEKDAYS" :key="w.value" :label="w.label" :value="w.value" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="开始时间" width="150">
          <template #default="{ row }">
            <el-select v-model="row.startTime" style="width: 120px">
              <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="结束时间" width="150">
          <template #default="{ row }">
            <el-select v-model="row.endTime" style="width: 120px">
              <el-option v-for="t in TIME_OPTIONS" :key="t" :label="t" :value="t" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <el-select v-model="row.status" style="width: 110px">
              <el-option label="启用" value="ENABLED" />
              <el-option label="停用" value="DISABLED" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeRule($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="toolbar">
        <el-button @click="addRule">新增规则</el-button>
        <el-button type="primary" :loading="rulesSaving" @click="saveRules">保存规则</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>开放例外</span>
          <div class="filters">
            <el-date-picker v-model="filterFrom" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" />
            <el-date-picker v-model="filterTo" type="date" value-format="YYYY-MM-DD" placeholder="结束日期" />
            <el-button @click="searchExceptions">查询</el-button>
            <el-button type="primary" @click="openCreate">新建例外</el-button>
          </div>
        </div>
      </template>
      <el-table :data="exceptions" border stripe>
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="row.type === 'OPEN' ? 'success' : 'danger'" size="small">
              {{ row.type === 'OPEN' ? '临时开放' : '临时关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="startAt" label="开始" min-width="190" />
        <el-table-column prop="endAt" label="结束" min-width="190" />
        <el-table-column prop="reason" label="原因" min-width="140" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
              {{ row.status === 'ACTIVE' ? '生效' : '已撤销' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button v-if="row.status === 'ACTIVE'" link type="danger" @click="revoke(row)">撤销</el-button>
            <span v-else class="muted">{{ row.revokeReason ?? '-' }}</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination">
        <el-pagination v-model:current-page="exceptionPage" v-model:page-size="exceptionPageSize"
          :total="exceptionsTotal" layout="total, prev, pager, next" background
          @current-change="onExceptionPage" />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" title="新建开放例外" width="520px">
      <el-form label-width="90px">
        <el-form-item label="类型" required>
          <el-radio-group v-model="form.type">
            <el-radio value="CLOSED">临时关闭</el-radio>
            <el-radio value="OPEN">临时开放</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="起止时间" required>
          <el-date-picker v-model="form.range" type="datetimerange" value-format="YYYY-MM-DDTHH:mm:ss"
            range-separator="至" start-placeholder="开始时间" end-placeholder="结束时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="form.reason" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
        <el-alert type="info" :closable="false" title="OPEN 例外不得与校园休息时间（22:00—次日06:00）重叠；CLOSED 例外不自动取消已有预约。" />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="dialogSaving" @click="submitException">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.block { margin-bottom: 16px; }
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.toolbar { display: flex; gap: 8px; margin-top: 12px; }
.filters { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.pagination { display: flex; justify-content: flex-end; margin-top: 12px; }
.muted { color: #909399; font-size: 12px; }
</style>
