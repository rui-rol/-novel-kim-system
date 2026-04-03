<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  mapList: { type: Array, default: () => [] }
})

const zoom = ref(1)
const selectedId = ref('')
const showLinks = ref(true)
const showTerrain = ref(true)
const showGrid = ref(true)
const showLabels = ref(true)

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

const terrainBlobs = computed(() => {
  if (!showTerrain.value) return []
  return normalizedNodes.value.map((node) => ({
    id: node.id,
    x: node.x,
    y: node.y,
    r: 84 + node.level * 18,
    color: typeColorMap[node.type] || '#64748b'
  }))
})

const xTicks = computed(() => {
  const list = []
  for (let x = 100; x <= 900; x += 100) {
    list.push({ x, label: formatLon(x) })
  }
  return list
})

const yTicks = computed(() => {
  const list = []
  for (let y = 100; y <= 460; y += 90) {
    list.push({ y, label: formatLat(y) })
  }
  return list
})

const selectedNode = computed(() => {
  if (!normalizedNodes.value.length) return null
  return normalizedNodes.value.find((n) => n.id === selectedId.value) || normalizedNodes.value[0]
})

const scaleDistance = computed(() => {
  const base = Math.round((180 / zoom.value) / 10) * 10
  return Math.max(20, base)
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

const zoomIn = () => { zoom.value = Math.min(2.4, Number((zoom.value + 0.2).toFixed(1))) }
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

function formatLon(x) {
  const val = Math.round((x - 500) / 4)
  return `${val >= 0 ? 'E' : 'W'}${Math.abs(val)}`
}

function formatLat(y) {
  const val = Math.round((260 - y) / 4)
  return `${val >= 0 ? 'N' : 'S'}${Math.abs(val)}`
}

function formatCoord(node) {
  return `${formatLat(node.y)} · ${formatLon(node.x)}`
}
</script>

<template>
  <div class="map-layout">
    <div class="canvas-panel">
      <div class="toolbar">
        <div class="left">
          <el-tag type="info">星图沙盘（拟真模式）</el-tag>
          <el-switch v-model="showTerrain" inline-prompt active-text="地形" inactive-text="地形" />
          <el-switch v-model="showGrid" inline-prompt active-text="坐标" inactive-text="坐标" />
          <el-switch v-model="showLinks" inline-prompt active-text="航线" inactive-text="航线" />
          <el-switch v-model="showLabels" inline-prompt active-text="地名" inactive-text="地名" />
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
            <stop offset="0%" stop-color="#cde2f2" />
            <stop offset="100%" stop-color="#d7ecd8" />
          </linearGradient>
          <pattern id="grid" width="50" height="50" patternUnits="userSpaceOnUse">
            <path d="M 50 0 L 0 0 0 50" fill="none" stroke="#8fa8bf" stroke-width="0.8" opacity="0.35" />
          </pattern>
          <filter id="terrain-blur" x="-20%" y="-20%" width="140%" height="140%">
            <feGaussianBlur stdDeviation="16" />
          </filter>
        </defs>

        <rect x="0" y="0" width="1000" height="520" fill="url(#bg-grad)" />

        <g v-if="showTerrain">
          <circle
            v-for="blob in terrainBlobs"
            :key="blob.id"
            :cx="blob.x"
            :cy="blob.y"
            :r="blob.r"
            :fill="blob.color"
            opacity="0.14"
            filter="url(#terrain-blur)"
          />
        </g>

        <rect v-if="showGrid" x="0" y="0" width="1000" height="520" fill="url(#grid)" />

        <g v-if="showGrid" class="tick-layer">
          <g v-for="tick in xTicks" :key="`x-${tick.x}`">
            <line :x1="tick.x" y1="0" :x2="tick.x" y2="8" stroke="#334155" stroke-opacity="0.5" />
            <text :x="tick.x" y="20" text-anchor="middle" class="tick">{{ tick.label }}</text>
          </g>
          <g v-for="tick in yTicks" :key="`y-${tick.y}`">
            <line x1="0" :y1="tick.y" x2="8" :y2="tick.y" stroke="#334155" stroke-opacity="0.5" />
            <text x="14" :y="tick.y + 4" class="tick">{{ tick.label }}</text>
          </g>
        </g>

        <text x="492" y="30" class="dir">N</text>
        <text x="492" y="510" class="dir">S</text>
        <text x="968" y="266" class="dir">E</text>
        <text x="22" y="266" class="dir">W</text>

        <g v-if="showLinks">
          <line
            v-for="(edge, index) in edges"
            :key="index"
            :x1="edge.source.x"
            :y1="edge.source.y"
            :x2="edge.target.x"
            :y2="edge.target.y"
            stroke="#334155"
            stroke-width="1.8"
            stroke-dasharray="7 4"
            opacity="0.82"
          />
        </g>

        <g v-for="node in normalizedNodes" :key="node.id" class="node-group" @click="selectNode(node.id)">
          <circle
            :cx="node.x"
            :cy="node.y"
            :r="nodeRadius(node) + 8"
            :fill="nodeColor(node)"
            opacity="0.18"
          />
          <circle
            :cx="node.x"
            :cy="node.y"
            :r="nodeRadius(node)"
            :fill="nodeColor(node)"
            :stroke="selectedId === node.id ? '#0f172a' : '#f8fafc'"
            :stroke-width="selectedId === node.id ? 3 : 2"
          />

          <g v-if="showLabels">
            <text :x="node.x + nodeRadius(node) + 8" :y="node.y + 4" class="label">{{ node.name }}</text>
            <text :x="node.x + nodeRadius(node) + 8" :y="node.y + 20" class="sub-label">{{ formatCoord(node) }}</text>
          </g>
        </g>

        <g class="compass" transform="translate(914,78)">
          <circle cx="0" cy="0" r="28" fill="#f8fafc" stroke="#0f172a" stroke-width="1.5" />
          <polygon points="0,-23 6,0 0,-6 -6,0" fill="#dc2626" />
          <polygon points="0,23 6,0 0,6 -6,0" fill="#1e293b" />
          <text x="0" y="-33" text-anchor="middle" class="compass-text">N</text>
          <text x="0" y="40" text-anchor="middle" class="compass-text">S</text>
          <text x="34" y="4" text-anchor="middle" class="compass-text">E</text>
          <text x="-34" y="4" text-anchor="middle" class="compass-text">W</text>
        </g>

        <g class="scale" transform="translate(62,486)">
          <line x1="0" y1="0" x2="140" y2="0" stroke="#0f172a" stroke-width="2.2" />
          <line x1="0" y1="-6" x2="0" y2="6" stroke="#0f172a" stroke-width="2" />
          <line x1="70" y1="-6" x2="70" y2="6" stroke="#0f172a" stroke-width="2" />
          <line x1="140" y1="-6" x2="140" y2="6" stroke="#0f172a" stroke-width="2" />
          <text x="0" y="-10" class="scale-text">0</text>
          <text x="62" y="-10" class="scale-text">{{ Math.round(scaleDistance / 2) }}</text>
          <text x="130" y="-10" class="scale-text">{{ scaleDistance }} km</text>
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
        <div class="field"><b>方位定位：</b>{{ formatCoord(selectedNode) }}</div>
        <div class="field"><b>势力：</b>{{ selectedNode.faction }}</div>
        <div class="field"><b>危险等级：</b><el-tag :type="dangerTagType[selectedNode.danger] || 'info'" size="small">{{ selectedNode.danger }}</el-tag></div>
        <div class="field"><b>画布坐标：</b>{{ selectedNode.x }}, {{ selectedNode.y }}</div>
        <div class="desc">{{ selectedNode.description }}</div>
      </el-card>

      <el-card shadow="never" style="margin-top: 12px">
        <template #header>地名索引</template>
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
            <small>{{ formatCoord(node) }}</small>
          </div>
        </el-scrollbar>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.map-layout {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 16px;
}
.canvas-panel {
  background: #ffffff;
  border: 1px solid #d7e0ea;
  border-radius: 12px;
  padding: 12px;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.5), 0 10px 28px rgba(15, 23, 42, 0.06);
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
  border-radius: 10px;
  border: 1px solid #c8d7e6;
  background: #fff;
}
.node-group { cursor: pointer; }
.label {
  font-size: 13px;
  font-weight: 600;
  fill: #0f172a;
  paint-order: stroke;
  stroke: rgba(255, 255, 255, 0.95);
  stroke-width: 3px;
}
.sub-label {
  font-size: 10px;
  fill: #334155;
  paint-order: stroke;
  stroke: rgba(255, 255, 255, 0.95);
  stroke-width: 2px;
}
.tick {
  font-size: 10px;
  fill: #334155;
  letter-spacing: 0.4px;
}
.dir {
  font-size: 12px;
  fill: #0f172a;
  font-weight: 700;
  opacity: 0.65;
}
.compass-text {
  font-size: 11px;
  fill: #0f172a;
  font-weight: 700;
}
.scale-text {
  font-size: 10px;
  fill: #0f172a;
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
  line-height: 1.65;
}
.node-row {
  display: grid;
  grid-template-columns: 10px 1fr auto;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
}
.node-row small {
  color: #64748b;
  font-size: 11px;
}
.node-row:hover { background: #f1f5f9; }
.node-row.active { background: #dbeafe; }
.node-row i {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  display: inline-block;
}
@media (max-width: 1180px) {
  .map-layout {
    grid-template-columns: 1fr;
  }
}
</style>
