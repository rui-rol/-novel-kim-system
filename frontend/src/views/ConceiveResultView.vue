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
  assistantReply: '',
  coreHook: '',
  coreConflict: '',
  outline: [],
  world: '',
  mainLine: [],
  characters: [],
  factions: [],
  relations: [],
  foreshadows: [],
  map: [],
  inspirations: []
})

const outlineText = computed({
  get: () => (aiResult.value.outline || []).join('\n'),
  set: (v) => { aiResult.value.outline = v.split('\n').map((s) => s.trim()).filter(Boolean) }
})

const toStringArray = (value) => {
  if (!Array.isArray(value)) return []
  return value.map((item) => String(item || '').trim()).filter(Boolean)
}

const toObjectArray = (value) => (Array.isArray(value) ? value : [])

const normalizeResult = (source) => {
  let obj = source
  if (typeof source === 'string') {
    try { obj = JSON.parse(source) } catch { obj = { raw: source } }
  }
  return {
    assistantReply: obj.assistantReply || obj.fieldReply || obj.reply || '',
    coreHook: obj.coreHook || '',
    coreConflict: obj.coreConflict || '',
    outline: toStringArray(obj.outline),
    world: obj.world || '',
    mainLine: toObjectArray(obj.mainLine),
    characters: toObjectArray(obj.characters),
    factions: toObjectArray(obj.factions),
    relations: toObjectArray(obj.relations),
    foreshadows: toObjectArray(obj.foreshadows),
    map: toObjectArray(obj.map),
    inspirations: toStringArray(obj.inspirations)
  }
}

const load = async () => {
  loading.value = true
  try {
    const data = await conceiveDetailApi(id)
    meta.value = data
    version.value = data.updateVersion || 1
    aiResult.value = normalizeResult(data.aiResultJson)
  } catch {
    ElMessage.warning('该构思无法访问，可能不属于当前账号或已被删除，已为你跳转到历史列表')
    router.push('/conceive/history')
  } finally {
    loading.value = false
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

const removeRow = (listName, index) => {
  aiResult.value[listName].splice(index, 1)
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
          <el-input v-model="aiResult.coreHook" placeholder="一句话卖点（核心钩子）" style="margin-bottom: 10px" />
          <el-input v-model="aiResult.coreConflict" placeholder="核心冲突" style="margin-bottom: 10px" />
          <outline-chart :outline="aiResult.outline" />
          <el-input v-model="outlineText" type="textarea" :rows="8" style="margin-top: 12px" />
        </el-tab-pane>

        <el-tab-pane label="世界观" name="world">
          <el-input v-model="aiResult.world" type="textarea" :rows="12" />
        </el-tab-pane>

        <el-tab-pane label="主线" name="mainline">
          <el-button type="primary" plain size="small" @click="aiResult.mainLine.push({ phase:'', goal:'', obstacle:'', payoff:'' })">新增阶段</el-button>
          <el-table :data="aiResult.mainLine" border style="margin-top:8px">
            <el-table-column label="阶段" width="120"><template #default="{ row }"><el-input v-model="row.phase" /></template></el-table-column>
            <el-table-column label="目标"><template #default="{ row }"><el-input v-model="row.goal" /></template></el-table-column>
            <el-table-column label="阻碍"><template #default="{ row }"><el-input v-model="row.obstacle" /></template></el-table-column>
            <el-table-column label="阶段回报"><template #default="{ row }"><el-input v-model="row.payoff" /></template></el-table-column>
            <el-table-column label="操作" width="90"><template #default="{ $index }"><el-button type="danger" link @click="removeRow('mainLine', $index)">删除</el-button></template></el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="人物" name="characters">
          <el-button type="primary" plain size="small" @click="aiResult.characters.push({ name:'', goal:'' })">新增人物</el-button>
          <el-table :data="aiResult.characters" border style="margin-top:8px">
            <el-table-column label="姓名"><template #default="{ row }"><el-input v-model="row.name" /></template></el-table-column>
            <el-table-column label="目标"><template #default="{ row }"><el-input v-model="row.goal" /></template></el-table-column>
            <el-table-column label="操作" width="90"><template #default="{ $index }"><el-button type="danger" link @click="removeRow('characters', $index)">删除</el-button></template></el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="势力" name="factions">
          <el-button type="primary" plain size="small" @click="aiResult.factions.push({ name:'', stance:'', goal:'' })">新增势力</el-button>
          <el-table :data="aiResult.factions" border style="margin-top:8px">
            <el-table-column label="势力名" width="180"><template #default="{ row }"><el-input v-model="row.name" /></template></el-table-column>
            <el-table-column label="立场"><template #default="{ row }"><el-input v-model="row.stance" /></template></el-table-column>
            <el-table-column label="目标"><template #default="{ row }"><el-input v-model="row.goal" /></template></el-table-column>
            <el-table-column label="操作" width="90"><template #default="{ $index }"><el-button type="danger" link @click="removeRow('factions', $index)">删除</el-button></template></el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="关系网" name="relations">
          <relation-graph :relations="aiResult.relations" />
          <el-divider />
          <el-button type="primary" plain size="small" @click="aiResult.relations.push({ source:'', target:'', label:'' })">新增关系</el-button>
          <el-table :data="aiResult.relations" border style="margin-top:8px">
            <el-table-column label="人物A"><template #default="{ row }"><el-input v-model="row.source" /></template></el-table-column>
            <el-table-column label="人物B"><template #default="{ row }"><el-input v-model="row.target" /></template></el-table-column>
            <el-table-column label="关系"><template #default="{ row }"><el-input v-model="row.label" /></template></el-table-column>
            <el-table-column label="操作" width="90"><template #default="{ $index }"><el-button type="danger" link @click="removeRow('relations', $index)">删除</el-button></template></el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="伏笔" name="foreshadows">
          <el-button type="primary" plain size="small" @click="aiResult.foreshadows.push({ setup:'', payoff:'', timing:'' })">新增伏笔</el-button>
          <el-table :data="aiResult.foreshadows" border style="margin-top:8px">
            <el-table-column label="埋设点"><template #default="{ row }"><el-input v-model="row.setup" /></template></el-table-column>
            <el-table-column label="回收点"><template #default="{ row }"><el-input v-model="row.payoff" /></template></el-table-column>
            <el-table-column label="时机" width="160"><template #default="{ row }"><el-input v-model="row.timing" /></template></el-table-column>
            <el-table-column label="操作" width="90"><template #default="{ $index }"><el-button type="danger" link @click="removeRow('foreshadows', $index)">删除</el-button></template></el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="地图" name="map">
          <world-map :map-list="aiResult.map" />
        </el-tab-pane>

        <el-tab-pane label="灵感" name="inspirations">
          <el-tag
            v-for="(tag, i) in aiResult.inspirations"
            :key="i"
            closable
            style="margin-right:8px"
            @close="removeRow('inspirations', i)"
          >{{ tag }}</el-tag>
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
