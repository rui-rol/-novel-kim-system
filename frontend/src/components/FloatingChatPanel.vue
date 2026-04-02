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
const x = ref(window.innerWidth - 420)
const y = ref(window.innerHeight - 520)
let dragging = false
let offsetX = 0
let offsetY = 0
let latestPatch = null

// 面板拖拽逻辑：按住标题栏可移动悬浮窗。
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
  records.value = await aiChatRecordApi(props.conceiveId)
}

const send = async () => {
  if (!input.value.trim()) return
  loading.value = true
  try {
    const res = await aiChatSendApi({ conceiveId: props.conceiveId, message: input.value })
    records.value.push({ userMsg: input.value, aiReply: res.reply, createTime: new Date().toLocaleString() })
    latestPatch = res.patch
    input.value = ''
  } finally {
    loading.value = false
  }
}

// 将模型返回 patch 合并到当前构思结果，避免覆盖未改动模块。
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
  if (!latestPatch) {
    ElMessage.warning('当前没有可同步的微调内容')
    return
  }
  const merged = deepMerge(props.aiResult, latestPatch)
  await aiChatSyncApi({ conceiveId: props.conceiveId, aiResult: merged })
  ElMessage.success('微调已同步到构思结果')
  emit('synced', merged)
  latestPatch = null
}

watch(() => props.conceiveId, loadRecords)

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
      <el-button size="small" text @click.stop="visible = !visible">{{ visible ? '收起' : '开' }}</el-button>
    </div>
    <div v-if="visible" class="chat-body">
      <div class="records">
        <div v-for="(r, i) in records" :key="i" class="item">
          <div class="u">你：{{ r.userMsg }}</div>
          <div class="a">AI：{{ r.aiReply }}</div>
        </div>
      </div>
      <el-input v-model="input" type="textarea" :rows="3" placeholder="例如：把男主和女主关系改为竞争合作" />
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
.chat-body { padding: 10px; }
.records { max-height: 220px; overflow: auto; margin-bottom: 8px; }
.item { font-size: 13px; margin-bottom: 6px; padding: 8px; background: #f8fafc; border-radius: 6px; }
.u { color: #1d4ed8; margin-bottom: 4px; }
.a { color: #111827; }
.ops { margin-top: 8px; display: flex; gap: 8px; justify-content: flex-end; }
</style>
