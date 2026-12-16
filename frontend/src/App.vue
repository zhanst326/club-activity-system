
<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getHealth, getDatabaseHealth } from '@/api/health'

const backendStatus = ref('未检测')
const databaseStatus = ref('未检测')

const backendResult = ref(null)
const databaseResult = ref(null)

const loading = ref(false)

async function checkEnvironment() {
  loading.value = true

  backendStatus.value = '检测中'
  databaseStatus.value = '检测中'

  backendResult.value = null
  databaseResult.value = null

  try {
    backendResult.value = await getHealth()

    backendStatus.value =
      backendResult.value?.status === 'UP'
        ? '正常'
        : '异常'
  } catch (error) {
    backendStatus.value = '异常'

    backendResult.value = {
      message: error.message,
    }
  }

  try {
    databaseResult.value = await getDatabaseHealth()

    databaseStatus.value =
      databaseResult.value?.status === 'UP' &&
      databaseResult.value?.connectionTest === 1 &&
      databaseResult.value?.database === 'club_activity'
        ? '正常'
        : '异常'
  } catch (error) {
    databaseStatus.value = '异常'

    databaseResult.value = {
      message: error.message,
    }
  } finally {
    loading.value = false
  }

  if (
    backendStatus.value === '正常' &&
    databaseStatus.value === '正常'
  ) {
    ElMessage.success('全部运行环境检测通过！')
  } else {
    ElMessage.error('部分环境检测失败，请检查服务状态')
  }
}

function statusType(status) {
  if (status === '正常') return 'success'
  if (status === '异常') return 'danger'
  if (status === '检测中') return 'warning'

  return 'info'
}
</script>

<template>
  <div class="page">
    <el-card class="main-card">
      <template #header>
        <h2>高校社团活动管理系统</h2>
        <p>开发运行环境诊断</p>
      </template>

      <el-descriptions :column="1" border>
        <el-descriptions-item label="前端服务">
          <el-tag type="success">正常</el-tag>
        </el-descriptions-item>

        <el-descriptions-item label="后端服务">
          <el-tag :type="statusType(backendStatus)">
            {{ backendStatus }}
          </el-tag>
        </el-descriptions-item>

        <el-descriptions-item label="数据库连接">
          <el-tag :type="statusType(databaseStatus)">
            {{ databaseStatus }}
          </el-tag>
        </el-descriptions-item>
      </el-descriptions>

      <el-button
        class="check-button"
        type="primary"
        :loading="loading"
        @click="checkEnvironment"
      >
        开始环境检测
      </el-button>

      <el-divider>后端响应</el-divider>

      <pre>{{ JSON.stringify(backendResult, null, 2) }}</pre>

      <el-divider>数据库响应</el-divider>

      <pre>{{ JSON.stringify(databaseResult, null, 2) }}</pre>
    </el-card>
  </div>
</template>

<style>
body {
  margin: 0;
}
</style>

<style scoped>
.page {
  min-height: 100vh;
  box-sizing: border-box;
  background: #f5f7fa;
  padding: 48px 24px;
}

.main-card {
  max-width: 760px;
  margin: 0 auto;
}

h2 {
  margin: 0 0 8px;
}

p {
  margin: 0;
  color: #909399;
}

.check-button {
  margin-top: 20px;
}

pre {
  background: #f5f7fa;
  padding: 16px;
  border-radius: 6px;
  overflow-x: auto;
  line-height: 1.6;
  font-size: 14px;
}
</style>
