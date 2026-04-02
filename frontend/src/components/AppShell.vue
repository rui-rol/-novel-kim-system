<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../store/auth'

const router = useRouter()
const auth = useAuthStore()

const logout = () => {
  auth.logout()
  router.push('/login')
}
</script>

<template>
  <div class="layout">
    <el-header class="header">
      <div class="logo">小说智能构思生成系统（Kimi版）</div>
      <div class="actions">
        <el-button text @click="router.push('/index')">构思</el-button>
        <el-button text @click="router.push('/conceive/history')">历史</el-button>
        <el-button text @click="router.push('/user/center')">个人中心</el-button>
        <el-button type="danger" plain size="small" @click="logout">退出</el-button>
      </div>
    </el-header>
    <el-main class="main"><slot /></el-main>
  </div>
</template>

<style scoped>
.layout { min-height: 100vh; background: #f5f7fa; }
.header { display: flex; justify-content: space-between; align-items: center; background: #111827; color: #fff; padding: 0 20px; }
.logo { font-weight: 700; }
.main { padding: 24px; }
.actions :deep(.el-button) { color: #fff; }
</style>
