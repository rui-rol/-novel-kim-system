<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { aiChatRecordApi, aiChatSendApi, aiChatSyncApi } from '../api/ai'
import { ElMessage } from 'element-plus'

const props = defineProps({
  conceiveId: { type: Number, required: true },
  aiResult: { type: Object, required: true }
})

const emit = defineEmits(['synced'])

const visible = ref(true)
const loading = ref(false)
const records = ref([])
const input = ref('')
const latestPatch = ref(null)
const x = ref(window.innerWidth - 420)
const y = ref(window.innerHeight - 520)
let dragging = false
let offsetX = 0
let offsetY = 0

const startDrag = (e) => {
  dragging = true
  offsetX = e.clientX - x.value
  offsetY = e.clientY - y.value
}

const onMove = (e) => {
  if (!dragging) return
  x.value = Math.max(0, Math.min(window.innerWidth - 360, e.clientX - offsetX))
  y.value = Math.max(0, Math.min(window.innerHeight - 80, e.clientY - offsetY))
}

const onUp = () => { dragging = false }

window.addEventListener('mousemove', onMove)
window.addEventListener('mouseup', onUp)

const loadRecords = async () => {
  try {
    records.value = await aiChatRecordApi(props.conceiveId)
  } catch {
    // 消息由全局拦截器处理；这里吞掉异常避免 Vue 抛未处理警告。
  }
}

const parsePatch = (patch) => {
  if (patch == null) return null
  if (typeof patch === 'string') {
    try {
      return JSON.parse(patch)
    } catch {
      return null
    }
  }
  if (typeof patch === 'object') return patch
  return null
}

const hasMeaningfulPatch = (patch) => {
  if (patch == null) return false
  if (Array.isArray(patch)) return patch.length > 0
  if (typeof patch === 'object') return Object.keys(patch).length > 0
  return !!String(patch).trim()
}

const send = async () => {
  if (!input.value.trim()) return
  loading.value = true
  try {
    const userText = input.value
    const res = await aiChatSendApi({ conceiveId: props.conceiveId, message: userText })
    records.value.push({ userMsg: userText, aiReply: res.reply, createTime: new Date().toLocaleString() })
    latestPatch.value = parsePatch(res.patch)
    input.value = ''

    if (!hasMeaningfulPatch(latestPatch.value)) {
      ElMessage.warning('这次微调只返回了说明，没有结构化改动。请再具体描述要改的字段。')
    } else {
      ElMessage.success('已收到微调补丁，点击“确认同步”即可写入页面')
    }
  } catch {
    // 具体错误由全局 axios 拦截器统一提示。
  } finally {
    loading.value = false
  }
}

const deepMerge = (target, patch) => {
  if (Array.isArray(patch)) return patch
  if (patch && typeof patch === 'object') {
    const out = { ...(target || {}) }
    Object.keys(patch).forEach((k) => {
      out[k] = deepMerge(target?.[k], patch[k])
    })
    return out
  }
  return patch
}

const syncPatch = async () => {
  if (!hasMeaningfulPatch(latestPatch.value)) {
    ElMessage.warning('当前没有可同步的微调内容')
    return
  }
  try {
    const merged = deepMerge(props.aiResult, latestPatch.value)
    await aiChatSyncApi({ conceiveId: props.conceiveId, aiResult: merged })
    ElMessage.success('微调已同步到构思结果')
    emit('synced', merged)
    latestPatch.value = null
    await loadRecords()
  } catch {
    // 具体错误由全局 axios 拦截器统一提示。
  }
}

watch(() => props.conceiveId, async () => {
  latestPatch.value = null
  await loadRecords()
})

onMounted(loadRecords)

onBeforeUnmount(() => {
  window.removeEventListener('mousemove', onMove)
  window.removeEventListener('mouseup', onUp)
})
</script>

<template>
  <div class="floating" :style="{ left: `${x}px`, top: `${y}px`, width: visible ? '360px' : '64px' }">
    <div class="chat-header" @mousedown="startDrag">
      <span v-if="visible">Kimi微调助手</span>
      <div class="header-right">
        <el-tag v-if="visible && latestPatch && Object.keys(latestPatch).length" size="small" type="success">有待同步补丁</el-tag>
        <el-button size="small" text @click.stop="visible = !visible">{{ visible ? '收起' : '开' }}</el-button>
      </div>
    </div>
    <div v-if="visible" class="chat-body">
      <div class="records">
        <div v-for="(r, i) in records" :key="i" class="item">
          <div class="u">你：{{ r.userMsg }}</div>
          <div class="a">AI：{{ r.aiReply }}</div>
        </div>
      </div>
      <el-input v-model="input" type="textarea" :rows="3" placeholder="例如：把地图中的‘遗迹禁区’改成‘云台遗迹’，危险等级改为高" />
      <div class="ops">
        <el-button type="primary" :loading="loading" @click="send">发送</el-button>
        <el-button type="success" @click="syncPatch">确认同步</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.floating { position: fixed; z-index: 2000; background: #fff; box-shadow: 0 12px 40px rgba(0, 0, 0, 0.18); border-radius: 10px; overflow: hidden; }
.chat-header { background: #111827; color: #fff; padding: 10px 12px; display: flex; justify-content: space-between; align-items: center; cursor: move; }
.header-right { display: flex; align-items: center; gap: 6px; }
.chat-body { padding: 10px; }
.records { max-height: 220px; overflow: auto; margin-bottom: 8px; }
.item { font-size: 13px; margin-bottom: 6px; padding: 8px; background: #f8fafc; border-radius: 6px; }
.u { color: #1d4ed8; margin-bottom: 4px; }
.a { color: #111827; white-space: pre-wrap; }
.ops { margin-top: 8px; display: flex; gap: 8px; justify-content: flex-end; }
</style>
