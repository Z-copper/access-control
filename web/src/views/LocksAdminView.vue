<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { hasRole } from '@/auth/session'
import {
  listLocks,
  createLock,
  bindLock,
  updateLockStatus,
  listRooms,
  type LockItem,
  type RoomSummary
} from '@/api/space'
import { ApiError } from '@/api/http'

const STATUS_LABEL: Record<string, string> = {
  NORMAL: '正常', FAULT: '故障', OFFLINE: '离线', DISABLED: '停用'
}
const STATUS_TAG: Record<string, 'success' | 'warning' | 'danger' | 'info'> = {
  NORMAL: 'success', FAULT: 'danger', OFFLINE: 'warning', DISABLED: 'info'
}

const loading = ref(false)
const locks = ref<LockItem[]>([])
const rooms = ref<RoomSummary[]>([])
const isSystemAdmin = computed(() => hasRole('SYSTEM_ADMIN'))

const createVisible = ref(false)
const createSaving = ref(false)
const createForm = reactive({ deviceCode: '' })

const bindVisible = ref(false)
const bindSaving = ref(false)
const bindTarget = ref<LockItem | null>(null)
const bindRoomId = ref<number | undefined>(undefined)

const statusVisible = ref(false)
const statusSaving = ref(false)
const statusTarget = ref<LockItem | null>(null)
const statusForm = reactive({ status: 'NORMAL', reason: '' })

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listLocks({ page: 1, pageSize: 100 })
    locks.value = data.rows
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    loading.value = false
  }
}

async function loadRooms() {
  try {
    const data = await listRooms({ page: 1, pageSize: 100 })
    rooms.value = data.rows
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

function openCreate() {
  createForm.deviceCode = ''
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.deviceCode.trim()) {
    ElMessage.warning('请填写设备编号')
    return
  }
  createSaving.value = true
  try {
    await createLock({ deviceCode: createForm.deviceCode.trim() })
    ElMessage.success('门锁已新建（默认停用，需绑定房间后才能恢复正常）')
    createVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    createSaving.value = false
  }
}

function openBind(row: LockItem) {
  bindTarget.value = row
  bindRoomId.value = row.roomId ? Number(row.roomId) : undefined
  bindVisible.value = true
}

async function submitBind() {
  if (!bindTarget.value || !bindRoomId.value) {
    ElMessage.warning('请选择要绑定的房间')
    return
  }
  bindSaving.value = true
  try {
    await bindLock(bindTarget.value.id, bindRoomId.value)
    ElMessage.success('门锁绑定已更新')
    bindVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    bindSaving.value = false
  }
}

async function unbind(row: LockItem) {
  try {
    await ElMessageBox.confirm(`确定解绑门锁 ${row.deviceCode} 与房间的绑定吗？`, '确认解绑', { type: 'warning' })
  } catch {
    return
  }
  try {
    await bindLock(row.id, null)
    ElMessage.success('已解绑')
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

function openStatus(row: LockItem) {
  statusTarget.value = row
  statusForm.status = row.status === 'NORMAL' ? 'FAULT' : 'NORMAL'
  statusForm.reason = ''
  statusVisible.value = true
}

async function submitStatus() {
  if (!statusTarget.value) return
  if (!statusForm.reason.trim()) {
    ElMessage.warning('请填写状态变更原因')
    return
  }
  statusSaving.value = true
  try {
    await updateLockStatus(statusTarget.value.id, statusForm.status, statusForm.reason.trim())
    ElMessage.success('门锁状态已更新')
    statusVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    statusSaving.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadRooms()])
})
</script>

<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button v-if="isSystemAdmin" type="primary" @click="openCreate">新建门锁</el-button>
      <el-text type="info" size="small">门锁状态：故障/停用会暂停该房间新预约与开锁；未绑定房间的门锁不能恢复正常。</el-text>
    </div>
    <el-table :data="locks" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="deviceCode" label="设备编号" min-width="160" />
      <el-table-column label="绑定房间" min-width="160">
        <template #default="{ row }">
          {{ row.roomName ? `${row.roomName}（ID ${row.roomId}）` : '未绑定' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="STATUS_TAG[row.status] ?? 'info'" size="small">{{ STATUS_LABEL[row.status] ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openBind(row)">绑定</el-button>
          <el-button link type="primary" :disabled="!row.roomId" @click="unbind(row)">解绑</el-button>
          <el-button link type="primary" @click="openStatus(row)">状态</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="createVisible" title="新建门锁" width="420px">
      <el-form label-width="90px">
        <el-form-item label="设备编号" required>
          <el-input v-model="createForm.deviceCode" maxlength="64" placeholder="如 LOCK-101" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bindVisible" :title="`绑定房间：${bindTarget?.deviceCode ?? ''}`" width="460px">
      <el-form label-width="90px">
        <el-form-item label="房间" required>
          <el-select v-model="bindRoomId" placeholder="选择房间" style="width: 100%">
            <el-option v-for="room in rooms" :key="room.id"
              :label="`${room.buildingName ?? ''} · ${room.roomName}（${room.roomCode}）`" :value="Number(room.id)" />
          </el-select>
        </el-form-item>
        <el-alert type="info" :closable="false" title="已绑定其他门锁的房间不能被重复绑定；解绑请使用列表中的“解绑”按钮。" />
      </el-form>
      <template #footer>
        <el-button @click="bindVisible = false">取消</el-button>
        <el-button type="primary" :loading="bindSaving" @click="submitBind">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="statusVisible" :title="`修改状态：${statusTarget?.deviceCode ?? ''}`" width="460px">
      <el-form label-width="90px">
        <el-form-item label="状态" required>
          <el-select v-model="statusForm.status" style="width: 100%">
            <el-option label="正常" value="NORMAL" />
            <el-option label="故障" value="FAULT" />
            <el-option label="停用" value="DISABLED" />
            <el-option label="离线" value="OFFLINE" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="statusForm.reason" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusVisible = false">取消</el-button>
        <el-button type="primary" :loading="statusSaving" @click="submitStatus">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; }
</style>
