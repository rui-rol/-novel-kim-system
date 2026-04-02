<script setup>
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { loginApi } from '../api/user'
import { useAuthStore } from '../store/auth'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ username: '', password: '' })

const submit = async () => {
  const res = await loginApi(form)
  auth.setToken(res.token)
  router.push('/index')
}
</script>

<template>
  <div class="auth-wrap">
    <el-card class="auth-card">
      <h2>登录</h2>
      <el-form :model="form" label-width="80px">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-button type="primary" @click="submit">登录</el-button>
        <el-button @click="router.push('/register')">去注册</el-button>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.auth-wrap { display: grid; place-items: center; min-height: 100vh; background: linear-gradient(120deg, #dbeafe, #fef3c7); }
.auth-card { width: 420px; }
</style>
