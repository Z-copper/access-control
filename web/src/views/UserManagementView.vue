<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createUser,
  getUserBuildings,
  listBuildings,
  listRoles,
  listUsers,
  replaceUserBuildings,
  replaceUserRoles,
  updateUserStatus,
  type BuildingItem,
  type RoleItem,
  type UserSummary
} from '@/api/user'
import { ApiError } from '@/api/http'

const loading = ref(false)
const users = ref<UserSummary[]>([])
const total = ref(0)
const query = reactive({ page: 1, pageSize: 10, username: '' })
const roles = ref<RoleItem[]>([])
const buildings = ref<BuildingItem[]>([])

const createVisible = ref(false)
const createLoading = ref(false)
const roleLabels: Record<string, string> = {
  SYSTEM_ADMIN: '系统管理员',
  ROOM_ADMIN: '房间管理员',
  STUDENT: '学生'
}
const roleLabel = (role: string) => roleLabels[role] ?? role
const createForm = reactive({
  username: '',
  displayName: '',
  studentNumber: '',
  initialPassword: '',
  roleCodes: [] as string[]
})

const rolesVisible = ref(false)
const rolesLoading = ref(false)
const roleTarget = ref<UserSummary | null>(null)
const roleSelection = ref<string[]>([])

const buildingsVisible = ref(false)
const buildingsLoading = ref(false)
const buildingTarget = ref<UserSummary | null>(null)
const buildingSelection = ref<number[]>([])

function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message + (error.traceId ? `（traceId：${error.traceId}）` : '')
  }
  return '操作失败，请稍后重试'
}

async function fetchUsers() {
  loading.value = true
  try {
    const data = await listUsers({
      page: query.page,
      pageSize: query.pageSize,
      username: query.username.trim() || undefined
    })
    users.value = data.rows
    total.value = data.total
  } catch (error) {
    ElMessage.error(describeError(error))
  } finally {
    loading.value = false
  }
}

async function search() {
  query.page = 1
  await fetchUsers()
}

async function resetSearch() {
  query.username = ''
  query.page = 1
  await fetchUsers()
}

async function fetchOptions() {
  try {
    const [roleData, buildingData] = await Promise.all([
      listRoles(),
      listBuildings({ page: 1, pageSize: 100 })
    ])
    roles.value = roleData.roles
    buildings.value = buildingData.rows
  } catch (error) {
    ElMessage.error(describeError(error))
  }
}

function openCreate() {
  createForm.username = ''
  createForm.displayName = ''
  createForm.studentNumber = ''
  createForm.initialPassword = ''
  createForm.roleCodes = []
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.username.trim() || !createForm.displayName.trim()) {
    ElMessage.warning('请填写用户名和显示名')
    return
  }
  if (createForm.initialPassword.length < 8) {
    ElMessage.warning('初始密码长度至少 8 位')
    return
  }
  if (createForm.roleCodes.length === 0) {
    ElMessage.warning('请至少选择一个角色')
    return
  }
  createLoading.value = true
  try {
    await createUser({
      username: createForm.username.trim(),
      displayName: createForm.displayName.trim(),
      initialPassword: createForm.initialPassword,
      studentNumber: createForm.studentNumber.trim() || undefined,
      roleCodes: createForm.roleCodes
    })
    ElMessage.success('用户已创建')
    createVisible.value = false
    await fetchUsers()
  } catch (error) {
    ElMessage.error(describeError(error))
  } finally {
    createLoading.value = false
  }
}

async function toggleStatus(row: UserSummary) {
  const next = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
  const label = next === 'DISABLED' ? '停用' : '启用'
  try {
    await ElMessageBox.confirm(`确定要${label}用户 ${row.username} 吗？${next === 'DISABLED' ? '停用后其登录令牌会立即失效。' : ''}`,
      '确认操作', { type: 'warning' })
  } catch {
    return
  }
  try {
    await updateUserStatus(row.id, next)
    ElMessage.success(`已${label}`)
    await fetchUsers()
  } catch (error) {
    ElMessage.error(describeError(error))
  }
}

async function openRoles(row: UserSummary) {
  roleTarget.value = row
  roleSelection.value = [...row.roles]
  rolesVisible.value = true
}

async function submitRoles() {
  if (!roleTarget.value) {
    return
  }
  rolesLoading.value = true
  try {
    await replaceUserRoles(roleTarget.value.id, roleSelection.value)
    ElMessage.success('角色已更新')
    rolesVisible.value = false
    await fetchUsers()
  } catch (error) {
    ElMessage.error(describeError(error))
  } finally {
    rolesLoading.value = false
  }
}

async function openBuildings(row: UserSummary) {
  if (!row.roles.includes('ROOM_ADMIN')) {
    ElMessage.warning('仅房间管理员需要设置楼栋范围')
    return
  }
  buildingTarget.value = row
  buildingSelection.value = []
  buildingsVisible.value = true
  buildingsLoading.value = true
  try {
    const data = await getUserBuildings(row.id)
    buildingSelection.value = data.buildingIds.map(Number)
  } catch (error) {
    ElMessage.error(describeError(error))
  } finally {
    buildingsLoading.value = false
  }
}

async function submitBuildings() {
  if (!buildingTarget.value) {
    return
  }
  buildingsLoading.value = true
  try {
    await replaceUserBuildings(buildingTarget.value.id, buildingSelection.value)
    ElMessage.success('楼栋范围已更新')
    buildingsVisible.value = false
    await fetchUsers()
  } catch (error) {
    ElMessage.error(describeError(error))
  } finally {
    buildingsLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([fetchUsers(), fetchOptions()])
})
</script>

<template>
  <div>
    <el-card shadow="never">
      <div class="toolbar">
        <el-input v-model="query.username" placeholder="按用户名筛选" clearable class="search-input"
          @keyup.enter="search" />
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetSearch">重置</el-button>
        <div class="spacer" />
        <el-button type="primary" @click="openCreate">新建用户</el-button>
      </div>

      <el-table :data="users" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="displayName" label="显示名" min-width="120" />
        <el-table-column prop="studentNumber" label="学号" min-width="120">
          <template #default="{ row }">{{ row.studentNumber ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="180">
          <template #default="{ row }">
            <el-tag v-for="role in row.roles" :key="role" size="small" class="tag">{{ roleLabel(role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" size="small">
              {{ row.status === 'ENABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openRoles(row)">角色</el-button>
            <el-button link type="primary" :disabled="!row.roles.includes('ROOM_ADMIN')"
              @click="openBuildings(row)">楼栋</el-button>
            <el-button link :type="row.status === 'ENABLED' ? 'danger' : 'success'"
              @click="toggleStatus(row)">{{ row.status === 'ENABLED' ? '停用' : '启用' }}</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.pageSize"
          :total="total" layout="total, prev, pager, next, sizes" :page-sizes="[10, 20, 50]"
          background @current-change="fetchUsers" @size-change="search" />
      </div>
    </el-card>

    <el-dialog v-model="createVisible" title="新建用户" width="520px">
      <el-form label-width="100px">
        <el-form-item label="用户名" required>
          <el-input v-model="createForm.username" placeholder="登录用户名" maxlength="64" />
        </el-form-item>
        <el-form-item label="显示名" required>
          <el-input v-model="createForm.displayName" placeholder="页面显示的名称" maxlength="64" />
        </el-form-item>
        <el-form-item label="学号">
          <el-input v-model="createForm.studentNumber" placeholder="可选" maxlength="64" />
        </el-form-item>
        <el-form-item label="初始密码" required>
          <el-input v-model="createForm.initialPassword" type="password" show-password
            placeholder="8 位以上，创建后仅保存哈希" />
        </el-form-item>
        <el-form-item label="角色" required>
          <el-checkbox-group v-model="createForm.roleCodes">
            <el-checkbox v-for="role in roles" :key="role.code" :value="role.code" :label="role.code">
              {{ role.name }}（{{ role.code }}）
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createLoading" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rolesVisible" :title="`编辑角色：${roleTarget?.username ?? ''}`" width="480px">
      <el-checkbox-group v-model="roleSelection">
        <el-checkbox v-for="role in roles" :key="role.code" :value="role.code" :label="role.code">
          {{ role.name }}（{{ role.code }}）
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="rolesVisible = false">取消</el-button>
        <el-button type="primary" :loading="rolesLoading" @click="submitRoles">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="buildingsVisible" :title="`楼栋范围：${buildingTarget?.username ?? ''}`" width="480px">
      <div v-loading="buildingsLoading">
        <el-checkbox-group v-model="buildingSelection">
          <el-checkbox v-for="building in buildings" :key="building.id" :value="Number(building.id)">
            {{ building.name }}（{{ building.code }}）
          </el-checkbox>
        </el-checkbox-group>
        <el-text v-if="buildings.length === 0" type="info">暂无可选楼栋</el-text>
      </div>
      <template #footer>
        <el-button @click="buildingsVisible = false">取消</el-button>
        <el-button type="primary" :loading="buildingsLoading" @click="submitBuildings">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}
.search-input {
  width: 240px;
}
.spacer {
  flex: 1;
}
.tag {
  margin-right: 4px;
  margin-bottom: 2px;
}
.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
