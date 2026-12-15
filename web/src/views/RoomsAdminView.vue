<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listBuildings, type BuildingItem } from '@/api/user'
import {
  listRooms,
  createRoom,
  updateRoom,
  type RoomSummary
} from '@/api/space'
import { ApiError } from '@/api/http'

const TYPE_LABEL: Record<string, string> = { STUDY: '自习间', ACTIVITY: '活动室' }
const STATUS_LABEL: Record<string, string> = { OPEN: '开放', CLOSED: '关闭', MAINTENANCE: '维护' }

const loading = ref(false)
const rooms = ref<RoomSummary[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const buildings = ref<BuildingItem[]>([])

const createVisible = ref(false)
const createSaving = ref(false)
const createForm = reactive({
  buildingId: 0 as number,
  roomType: 'STUDY' as 'STUDY' | 'ACTIVITY',
  roomCode: '',
  roomName: '',
  capacity: 1
})

const editVisible = ref(false)
const editSaving = ref(false)
const editTarget = ref<RoomSummary | null>(null)
const editForm = reactive({
  roomName: '',
  capacity: 1,
  status: 'OPEN' as 'OPEN' | 'CLOSED' | 'MAINTENANCE'
})

function errorText(error: unknown): string {
  return error instanceof ApiError ? error.message : '操作失败，请稍后重试'
}

async function load() {
  loading.value = true
  try {
    const data = await listRooms({ page: page.value, pageSize: pageSize.value })
    rooms.value = data.rows
    total.value = data.total
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    loading.value = false
  }
}

async function loadBuildings() {
  try {
    const data = await listBuildings({ page: 1, pageSize: 100 })
    buildings.value = data.rows
  } catch (error) {
    ElMessage.error(errorText(error))
  }
}

function openCreate() {
  createForm.buildingId = buildings.value.length ? Number(buildings.value[0].id) : 0
  createForm.roomType = 'STUDY'
  createForm.roomCode = ''
  createForm.roomName = ''
  createForm.capacity = 1
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.buildingId) {
    ElMessage.warning('请选择楼栋')
    return
  }
  if (!createForm.roomCode.trim() || !createForm.roomName.trim()) {
    ElMessage.warning('请填写房间编号与名称')
    return
  }
  if (createForm.capacity < 1) {
    ElMessage.warning('容量至少为 1')
    return
  }
  createSaving.value = true
  try {
    await createRoom({
      buildingId: createForm.buildingId,
      roomType: createForm.roomType,
      roomCode: createForm.roomCode.trim(),
      roomName: createForm.roomName.trim(),
      capacity: createForm.capacity
    })
    ElMessage.success('房间已新建')
    createVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    createSaving.value = false
  }
}

function openEdit(row: RoomSummary) {
  editTarget.value = row
  editForm.roomName = row.roomName
  editForm.capacity = row.capacity
  editForm.status = row.status
  editVisible.value = true
}

async function submitEdit() {
  if (!editTarget.value) return
  if (!editForm.roomName.trim()) {
    ElMessage.warning('请填写房间名称')
    return
  }
  editSaving.value = true
  try {
    await updateRoom(editTarget.value.id, {
      roomName: editForm.roomName.trim(),
      capacity: editForm.capacity,
      status: editForm.status
    })
    ElMessage.success('房间已更新')
    editVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorText(error))
  } finally {
    editSaving.value = false
  }
}

function onPageChange(value: number) {
  page.value = value
  load()
}

function onSizeChange(value: number) {
  pageSize.value = value
  page.value = 1
  load()
}

onMounted(async () => {
  await Promise.all([load(), loadBuildings()])
})
</script>

<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新建房间</el-button>
    </div>
    <el-table :data="rooms" v-loading="loading" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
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
      <el-table-column label="操作" width="90" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination">
      <el-pagination v-model:current-page="page" v-model:page-size="pageSize" :total="total"
        layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]" background
        @current-change="onPageChange" @size-change="onSizeChange" />
    </div>

    <el-dialog v-model="createVisible" title="新建房间" width="480px">
      <el-form label-width="90px">
        <el-form-item label="楼栋" required>
          <el-select v-model="createForm.buildingId" placeholder="选择楼栋" style="width: 100%">
            <el-option v-for="b in buildings" :key="b.id" :label="`${b.name}（${b.code}）`" :value="Number(b.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型" required>
          <el-select v-model="createForm.roomType" style="width: 100%">
            <el-option label="自习间" value="STUDY" />
            <el-option label="活动室" value="ACTIVITY" />
          </el-select>
        </el-form-item>
        <el-form-item label="编号" required>
          <el-input v-model="createForm.roomCode" maxlength="32" placeholder="楼栋内唯一，如 101" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="createForm.roomName" maxlength="100" />
        </el-form-item>
        <el-form-item label="容量" required>
          <el-input-number v-model="createForm.capacity" :min="1" :max="65535" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" :title="`编辑房间：${editTarget?.roomName ?? ''}`" width="460px">
      <el-form label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="editForm.roomName" maxlength="100" />
        </el-form-item>
        <el-form-item label="容量" required>
          <el-input-number v-model="editForm.capacity" :min="1" :max="65535" />
        </el-form-item>
        <el-form-item label="状态" required>
          <el-select v-model="editForm.status" style="width: 100%">
            <el-option label="开放" value="OPEN" />
            <el-option label="关闭" value="CLOSED" />
            <el-option label="维护" value="MAINTENANCE" />
          </el-select>
        </el-form-item>
        <el-alert type="info" :closable="false" title="关闭房间不会自动取消已有预约；房间类型与编号不可修改。" />
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.toolbar { margin-bottom: 16px; }
.pagination { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
