<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppShell from '../components/AppShell.vue'
import OutlineChart from '../components/OutlineChart.vue'
import RelationGraph from '../components/RelationGraph.vue'
import WorldMap from '../components/WorldMap.vue'
import FloatingChatPanel from '../components/FloatingChatPanel.vue'
import { conceiveDetailApi, conceiveSaveApi } from '../api/conceive'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)
const loading = ref(false)
const activeTab = ref('outline')
const version = ref(1)
const meta = ref({})
const aiResult = ref({
  outline: [],
  world: '',
  characters: [],
  relations: [],
  map: [],
  inspirations: []
})

const outlineText = computed({
  get: () => (aiResult.value.outline || []).join('\n'),
  set: (v) => { aiResult.value.outline = v.split('\n').map(s => s.trim()).filter(Boolean) }
})

// 加载构思详情并把后端 JSON 规范化成前端可编辑结构。
const load = async () => {
  loading.value = true
  try {
    const data = await conceiveDetailApi(id)
    meta.value = data
    version.value = data.updateVersion || 1
    aiResult.value = normalizeResult(data.aiResultJson)
  } catch (e) {
    // 常见原因：直接访问了不属于当前账号的构思ID（403）或记录不存在（404）
    ElMessage.warning('该构思无法访问，可能不属于当前账号或已被删除，已为你跳转到历史列表')
    router.push('/conceive/history')
  } finally {
    loading.value = false
  }
}

// 兼容后端返回 string/object 两种格式，统一字段兜底。
const normalizeResult = (source) => {
  let obj = source
  if (typeof source === 'string') {
    try { obj = JSON.parse(source) } catch { obj = { raw: source } }
  }

  const assistantReply = obj.assistantReply || obj.fieldReply || obj.reply || ''
  const outline = Array.isArray(obj.outline)
    ? obj.outline
    : (typeof obj.outline === 'string' ? obj.outline.split('\n').map(s => s.trim()).filter(Boolean) : [])

  return {
    assistantReply,
    outline,
    world: obj.world || '',
    characters: Array.isArray(obj.characters) ? obj.characters : [],
    relations: Array.isArray(obj.relations) ? obj.relations : [],
    map: Array.isArray(obj.map) ? obj.map : [],
    inspirations: Array.isArray(obj.inspirations) ? obj.inspirations : []
  }
}

const save = async () => {
  await conceiveSaveApi({ id, aiResult: aiResult.value })
  ElMessage.success('构思已保存')
}

const onSynced = (merged) => {
  aiResult.value = normalizeResult(merged)
  version.value += 1
}

onMounted(load)
</script>

<template>
  <app-shell>
    <el-card v-loading="loading">
      <template #header>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <div>
            <b>{{ meta.theme || '构思详情' }}</b>
            <el-tag style="margin-left: 10px">版本 v{{ version }}</el-tag>
          </div>
          <div>
            <el-button @click="router.push(`/chapter/list/${id}`)">进入章节写作</el-button>
            <el-button type="primary" @click="save">保存当前编辑</el-button>
          </div>
        </div>
      </template>

      <el-alert
        v-if="aiResult.assistantReply"
        :title="aiResult.assistantReply"
        type="info"
        :closable="false"
        style="margin-bottom: 12px"
      />

      <el-tabs v-model="activeTab">
        <el-tab-pane label="大纲" name="outline">
          <outline-chart :outline="aiResult.outline" />
          <el-input v-model="outlineText" type="textarea" :rows="8" style="margin-top: 12px" />
        </el-tab-pane>

        <el-tab-pane label="世界观" name="world">
          <el-input v-model="aiResult.world" type="textarea" :rows="12" />
        </el-tab-pane>

        <el-tab-pane label="人物" name="characters">
          <el-button type="primary" plain size="small" @click="aiResult.characters.push({ name:'', goal:'' })">新增人物</el-button>
          <el-table :data="aiResult.characters" border style="margin-top:8px">
            <el-table-column label="姓名">
              <template #default="{ row }"><el-input v-model="row.name" /></template>
            </el-table-column>
            <el-table-column label="目标">
              <template #default="{ row }"><el-input v-model="row.goal" /></template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="关系网" name="relations">
          <relation-graph :relations="aiResult.relations" />
          <el-divider />
          <el-table :data="aiResult.relations" border>
            <el-table-column prop="source" label="人物A" />
            <el-table-column prop="target" label="人物B" />
            <el-table-column prop="label" label="关系" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="地图" name="map">
          <world-map :map-list="aiResult.map" />
        </el-tab-pane>

        <el-tab-pane label="灵感" name="inspirations">
          <el-tag v-for="(tag,i) in aiResult.inspirations" :key="i" style="margin-right:8px">{{ tag }}</el-tag>
          <el-input
            style="margin-top:12px"
            placeholder="按回车新增灵感标签"
            @keydown.enter.prevent="(e) => { if(e.target.value){ aiResult.inspirations.push(e.target.value); e.target.value='' } }"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <floating-chat-panel :conceive-id="id" :ai-result="aiResult" @synced="onSynced" />
  </app-shell>
</template>
