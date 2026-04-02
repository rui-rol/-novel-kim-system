<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  mapList: { type: Array, default: () => [] }
})

const zoom = ref(1)
const selectedId = ref('')
const showLinks = ref(true)

const typeColorMap = {
  capital: '#f97316',
  city: '#0ea5e9',
  fortress: '#ef4444',
  wild: '#22c55e',
  ruin: '#a855f7',
  port: '#14b8a6'
}

const dangerTagType = {
  低: 'success',
  中: 'warning',
  高: 'danger'
}

const normalizedNodes = computed(() => {
  return (props.mapList || []).map((item, index) => {
    const id = item.id || `node-${index + 1}`
    const name = item.name || item.region || `区域${index + 1}`
    const description = item.description || item.feature || '暂无描述'
    const x = Number.isFinite(Number(item.x)) ? Number(item.x) : (140 + (index % 5) * 180)
    const y = Number.isFinite(Number(item.y)) ? Number(item.y) : (110 + Math.floor(index / 5) * 130)
    const level = Number.isFinite(Number(item.level)) ? Math.min(5, Math.max(1, Number(item.level))) : 2
    const type = item.type || 'city'
    const faction = item.faction || '中立'
    const danger = item.danger || '中'
    const links = Array.isArray(item.links) ? item.links : []
    return { id, name, description, x, y, level, type, faction, danger, links }
  })
})

const nodeMap = computed(() => {
  const m = new Map()
  normalizedNodes.value.forEach((n) => m.set(n.id, n))
  return m
})

const edges = computed(() => {
  if (!showLinks.value) return []
  const edgeSet = new Set()
  const edgeList = []
  normalizedNodes.value.forEach((node) => {
    ;(node.links || []).forEach((targetId) => {
      const target = nodeMap.value.get(targetId)
      if (!target) return
      const key = [node.id, target.id].sort().join('::')
      if (edgeSet.has(key)) return
      edgeSet.add(key)
      edgeList.push({ source: node, target })
    })
  })
  return edgeList
})

const selectedNode = computed(() => {
  if (!normalizedNodes.value.length) return null
  return normalizedNodes.value.find((n) => n.id === selectedId.value) || normalizedNodes.value[0]
})

const selectNode = (id) => {
  selectedId.value = id
}

watch(normalizedNodes, (nodes) => {
  if (!nodes.length) {
    selectedId.value = ''
    return
  }
  if (!selectedId.value || !nodes.find((n) => n.id === selectedId.value)) {
    selectedId.value = nodes[0].id
  }
}, { immediate: true })

const zoomIn = () => { zoom.value = Math.min(2, Number((zoom.value + 0.2).toFixed(1))) }
const zoomOut = () => { zoom.value = Math.max(0.8, Number((zoom.value - 0.2).toFixed(1))) }
const resetZoom = () => { zoom.value = 1 }

const viewBox = computed(() => {
  const baseWidth = 1000
  const baseHeight = 520
  const width = baseWidth / zoom.value
  const height = baseHeight / zoom.value
  const x = (baseWidth - width) / 2
  const y = (baseHeight - height) / 2
  return `${x} ${y} ${width} ${height}`
})

const nodeColor = (node) => typeColorMap[node.type] || '#3b82f6'
const nodeRadius = (node) => 10 + node.level * 2
</script>

<template>
  <div class="map-layout">
    <div class="canvas-panel">
      <div class="toolbar">
        <div class="left">
          <el-tag type="info">世界地图（互动版）</el-tag>
          <el-switch v-model="showLinks" inline-prompt active-text="连线开" inactive-text="连线关" />
        </div>
        <div class="right">
          <el-button size="small" @click="zoomOut">-</el-button>
          <span class="zoom-text">{{ Math.round(zoom * 100) }}%</span>
          <el-button size="small" @click="zoomIn">+</el-button>
          <el-button size="small" @click="resetZoom">重置</el-button>
        </div>
      </div>

      <el-empty v-if="!normalizedNodes.length" description="暂无地图数据" />
      <svg v-else class="map-svg" :viewBox="viewBox" preserveAspectRatio="xMidYMid meet">
        <defs>
          <linearGradient id="bg-grad" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#e0f2fe" />
            <stop offset="100%" stop-color="#f0fdf4" />
          </linearGradient>
          <pattern id="grid" width="40" height="40" patternUnits="userSpaceOnUse">
            <path d="M 40 0 L 0 0 0 40" fill="none" stroke="#dbeafe" stroke-width="1" />
          </pattern>
        </defs>

        <rect x="0" y="0" width="1000" height="520" fill="url(#bg-grad)" />
        <rect x="0" y="0" width="1000" height="520" fill="url(#grid)" opacity="0.8" />

        <g>
          <line
            v-for="(edge, index) in edges"
            :key="index"
            :x1="edge.source.x"
            :y1="edge.source.y"
            :x2="edge.target.x"
            :y2="edge.target.y"
            stroke="#64748b"
            stroke-width="2"
            stroke-dasharray="6 4"
            opacity="0.9"
          />
        </g>

        <g v-for="node in normalizedNodes" :key="node.id" class="node-group" @click="selectNode(node.id)">
          <circle
            :cx="node.x"
            :cy="node.y"
            :r="nodeRadius(node) + 8"
            :fill="nodeColor(node)"
            opacity="0.12"
          />
          <circle
            :cx="node.x"
            :cy="node.y"
            :r="nodeRadius(node)"
            :fill="nodeColor(node)"
            :stroke="selectedId === node.id ? '#111827' : '#ffffff'"
            :stroke-width="selectedId === node.id ? 3 : 2"
          />
          <text :x="node.x + nodeRadius(node) + 8" :y="node.y + 4" class="label">{{ node.name }}</text>
        </g>
      </svg>

      <div class="legend">
        <span v-for="(color, type) in typeColorMap" :key="type" class="legend-item">
          <i :style="{ background: color }"></i>{{ type }}
        </span>
      </div>
    </div>

    <div class="side-panel">
      <el-card v-if="selectedNode" shadow="never">
        <template #header>
          <div class="side-title">{{ selectedNode.name }}</div>
        </template>
        <div class="field"><b>势力：</b>{{ selectedNode.faction }}</div>
        <div class="field"><b>危险等级：</b><el-tag :type="dangerTagType[selectedNode.danger] || 'info'" size="small">{{ selectedNode.danger }}</el-tag></div>
        <div class="field"><b>坐标：</b>{{ selectedNode.x }}, {{ selectedNode.y }}</div>
        <div class="desc">{{ selectedNode.description }}</div>
      </el-card>

      <el-card shadow="never" style="margin-top: 12px">
        <template #header>区域列表</template>
        <el-scrollbar max-height="360px">
          <div
            v-for="node in normalizedNodes"
            :key="node.id"
            class="node-row"
            :class="{ active: selectedId === node.id }"
            @click="selectNode(node.id)"
          >
            <i :style="{ background: nodeColor(node) }"></i>
            <span>{{ node.name }}</span>
          </div>
        </el-scrollbar>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.map-layout {
  display: grid;
  grid-template-columns: 1fr 300px;
  gap: 16px;
}
.canvas-panel {
  background: #fff;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 12px;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}
.toolbar .left,
.toolbar .right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.zoom-text {
  width: 52px;
  text-align: center;
  color: #475569;
}
.map-svg {
  width: 100%;
  height: 520px;
  border-radius: 8px;
  border: 1px solid #dbeafe;
  background: #fff;
}
.node-group { cursor: pointer; }
.label {
  font-size: 13px;
  fill: #0f172a;
  paint-order: stroke;
  stroke: rgba(255, 255, 255, 0.85);
  stroke-width: 3px;
}
.legend {
  margin-top: 10px;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #475569;
  font-size: 12px;
}
.legend-item i {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  display: inline-block;
}
.side-panel .side-title {
  font-weight: 700;
  color: #0f172a;
}
.field {
  margin-bottom: 8px;
  color: #334155;
}
.desc {
  margin-top: 8px;
  padding: 8px;
  border-radius: 6px;
  background: #f8fafc;
  color: #1e293b;
}
.node-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
}
.node-row:hover { background: #f1f5f9; }
.node-row.active { background: #dbeafe; }
.node-row i {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  display: inline-block;
}
@media (max-width: 1100px) {
  .map-layout {
    grid-template-columns: 1fr;
  }
}
</style>
