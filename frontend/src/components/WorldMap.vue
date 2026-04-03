<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { InfoFilled } from '@element-plus/icons-vue'

const props = defineProps({
  mapList: { type: Array, default: () => [] }
})

const MAP_MIN_X = 40
const MAP_MAX_X = 960
const MAP_MIN_Y = 40
const MAP_MAX_Y = 480
const LABEL_DX_MIN = -220
const LABEL_DX_MAX = 220
const LABEL_DY_MIN = -140
const LABEL_DY_MAX = 140

const mapSvgRef = ref(null)
const zoom = ref(1)
const selectedId = ref('')
const showLinks = ref(true)
const showTerrain = ref(true)
const showGrid = ref(true)
const showLabels = ref(true)
const showBorders = ref(true)
const editMode = ref(false)
const nudgeStep = ref(5)

const draggingNodeId = ref('')
const draggingLabelId = ref('')
const dragOffsetX = ref(0)
const dragOffsetY = ref(0)

const typeMeta = {
  capital: { color: '#f97316', label: '都城' },
  city: { color: '#0ea5e9', label: '城市' },
  fortress: { color: '#ef4444', label: '要塞' },
  wild: { color: '#22c55e', label: '荒野' },
  ruin: { color: '#a855f7', label: '遗迹' },
  port: { color: '#14b8a6', label: '港口' }
}

const typeAlias = {
  都城: 'capital',
  主城: 'capital',
  首都: 'capital',
  城市: 'city',
  城镇: 'city',
  要塞: 'fortress',
  堡垒: 'fortress',
  防线: 'fortress',
  荒野: 'wild',
  野地: 'wild',
  野区: 'wild',
  遗迹: 'ruin',
  废墟: 'ruin',
  禁区: 'ruin',
  港口: 'port',
  港湾: 'port'
}

const dangerTagType = {
  低: 'success',
  中: 'warning',
  高: 'danger'
}

const regionTypeOptions = [
  { value: 'capital', label: '都城' },
  { value: 'city', label: '城市' },
  { value: 'fortress', label: '要塞' },
  { value: 'wild', label: '荒野' },
  { value: 'ruin', label: '遗迹' },
  { value: 'port', label: '港口' }
]

const dangerOptions = ['低', '中', '高']

const legendEntries = computed(() => Object.entries(typeMeta))

const getNodeId = (item, index) => item?.id || `node-${index + 1}`

const clampX = (x) => Math.max(MAP_MIN_X, Math.min(MAP_MAX_X, Number(x)))
const clampY = (y) => Math.max(MAP_MIN_Y, Math.min(MAP_MAX_Y, Number(y)))
const clampLabelDx = (dx) => Math.max(LABEL_DX_MIN, Math.min(LABEL_DX_MAX, Number(dx)))
const clampLabelDy = (dy) => Math.max(LABEL_DY_MIN, Math.min(LABEL_DY_MAX, Number(dy)))
const to1 = (v) => Number(Number(v).toFixed(1))

const nodeRadius = (node) => 10 + node.level * 2
const defaultLabelDx = (node) => nodeRadius(node) + 8
const defaultLabelDy = () => 4

function normalizeType(typeValue) {
  const key = String(typeValue || '').trim().toLowerCase()
  if (typeMeta[key]) return key
  if (typeAlias[typeValue]) return typeAlias[typeValue]
  return 'city'
}

function normalizeBoundaryPoints(rawValue) {
  if (!rawValue) return []

  if (Array.isArray(rawValue)) {
    return rawValue
      .map((p) => ({ x: Number(p?.x), y: Number(p?.y) }))
      .filter((p) => Number.isFinite(p.x) && Number.isFinite(p.y))
      .map((p) => ({ x: to1(clampX(p.x)), y: to1(clampY(p.y)) }))
  }

  if (typeof rawValue === 'string') {
    return rawValue
      .split(/[;|]/)
      .map((part) => part.trim())
      .filter(Boolean)
      .map((pair) => {
        const [x, y] = pair.split(',').map((n) => Number(n.trim()))
        return { x, y }
      })
      .filter((p) => Number.isFinite(p.x) && Number.isFinite(p.y))
      .map((p) => ({ x: to1(clampX(p.x)), y: to1(clampY(p.y)) }))
  }

  return []
}

function factionColor(name) {
  const palette = ['#0ea5e9', '#f97316', '#a855f7', '#22c55e', '#ef4444', '#14b8a6', '#f59e0b']
  const text = String(name || '中立')
  let hash = 0
  for (let i = 0; i < text.length; i += 1) hash = (hash * 31 + text.charCodeAt(i)) >>> 0
  return text === '中立' ? '#64748b' : palette[hash % palette.length]
}

function hexToRgba(hex, alpha = 1) {
  const value = hex.replace('#', '')
  const full = value.length === 3 ? value.split('').map((v) => v + v).join('') : value
  const int = Number.parseInt(full, 16)
  const r = (int >> 16) & 255
  const g = (int >> 8) & 255
  const b = int & 255
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

function convexHull(points) {
  if (points.length <= 1) return [...points]

  const sorted = [...points].sort((a, b) => (a.x - b.x) || (a.y - b.y))
  const cross = (o, a, b) => (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

  const lower = []
  for (const p of sorted) {
    while (lower.length >= 2 && cross(lower[lower.length - 2], lower[lower.length - 1], p) <= 0) lower.pop()
    lower.push(p)
  }

  const upper = []
  for (let i = sorted.length - 1; i >= 0; i -= 1) {
    const p = sorted[i]
    while (upper.length >= 2 && cross(upper[upper.length - 2], upper[upper.length - 1], p) <= 0) upper.pop()
    upper.push(p)
  }

  lower.pop()
  upper.pop()
  return lower.concat(upper)
}

function expandPolygon(points, factor = 1.12) {
  if (!points.length) return []
  const center = points.reduce((acc, p) => ({ x: acc.x + p.x, y: acc.y + p.y }), { x: 0, y: 0 })
  center.x /= points.length
  center.y /= points.length

  return points.map((p) => ({
    x: to1(clampX(center.x + (p.x - center.x) * factor)),
    y: to1(clampY(center.y + (p.y - center.y) * factor))
  }))
}

function polygonPath(points) {
  if (!points.length) return ''
  const d = points.map((p, idx) => `${idx === 0 ? 'M' : 'L'} ${p.x} ${p.y}`).join(' ')
  return `${d} Z`
}

function centroid(points) {
  if (!points.length) return { x: 0, y: 0 }
  const sum = points.reduce((acc, p) => ({ x: acc.x + p.x, y: acc.y + p.y }), { x: 0, y: 0 })
  return { x: sum.x / points.length, y: sum.y / points.length }
}

const normalizedNodes = computed(() => {
  return (props.mapList || []).map((item, index) => {
    const id = getNodeId(item, index)
    const name = item.name || item.region || `区域${index + 1}`
    const description = item.description || item.feature || '暂无描述'
    const x = Number.isFinite(Number(item.x)) ? Number(item.x) : (140 + (index % 5) * 180)
    const y = Number.isFinite(Number(item.y)) ? Number(item.y) : (110 + Math.floor(index / 5) * 130)
    const level = Number.isFinite(Number(item.level)) ? Math.min(5, Math.max(1, Number(item.level))) : 2
    const type = normalizeType(item.type)
    const faction = item.faction || '中立'
    const danger = item.danger || '中'
    const links = Array.isArray(item.links) ? item.links : []
    const boundaryPoints = normalizeBoundaryPoints(item.boundaryPoints || item.boundary || item.border)

    const baseNode = { id, name, description, x, y, level, type, faction, danger, links, boundaryPoints, rawIndex: index }
    const labelDx = Number.isFinite(Number(item.labelDx)) ? Number(item.labelDx) : defaultLabelDx(baseNode)
    const labelDy = Number.isFinite(Number(item.labelDy)) ? Number(item.labelDy) : defaultLabelDy(baseNode)

    return {
      ...baseNode,
      labelDx,
      labelDy,
      typeLabel: typeMeta[type]?.label || '城市'
    }
  })
})

const nodeMap = computed(() => {
  const m = new Map()
  normalizedNodes.value.forEach((n) => m.set(n.id, n))
  return m
})

const resolveNodeByLink = (linkToken) => {
  const token = String(linkToken || '').trim()
  if (!token) return null
  const byId = nodeMap.value.get(token)
  if (byId) return byId
  return normalizedNodes.value.find((n) => n.name === token) || null
}

const edges = computed(() => {
  if (!showLinks.value) return []
  const edgeSet = new Set()
  const edgeList = []
  normalizedNodes.value.forEach((node) => {
    ;(node.links || []).forEach((token) => {
      const target = resolveNodeByLink(token)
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
    color: typeMeta[node.type]?.color || '#64748b'
  }))
})

const factionBoundaries = computed(() => {
  if (!showBorders.value) return []

  const group = new Map()
  normalizedNodes.value.forEach((node) => {
    const key = node.faction || '中立'
    if (!group.has(key)) group.set(key, [])
    group.get(key).push(node)
  })

  const boundaries = []
  group.forEach((nodes, faction) => {
    const points = []
    const seen = new Set()

    const addPoint = (x, y) => {
      const key = `${to1(x)}_${to1(y)}`
      if (seen.has(key)) return
      seen.add(key)
      points.push({ x: to1(clampX(x)), y: to1(clampY(y)) })
    }

    nodes.forEach((node) => {
      addPoint(node.x, node.y)
      node.boundaryPoints.forEach((p) => addPoint(p.x, p.y))
    })

    const stroke = factionColor(faction)
    const fill = hexToRgba(stroke, 0.09)

    if (points.length >= 3) {
      const hull = expandPolygon(convexHull(points), 1.15)
      const center = centroid(hull)
      boundaries.push({
        faction,
        kind: 'polygon',
        stroke,
        fill,
        path: polygonPath(hull),
        center
      })
      return
    }

    if (points.length === 2) {
      boundaries.push({
        faction,
        kind: 'line',
        stroke,
        fill,
        p1: points[0],
        p2: points[1],
        center: centroid(points)
      })
      return
    }

    if (points.length === 1) {
      boundaries.push({
        faction,
        kind: 'circle',
        stroke,
        fill,
        center: points[0],
        radius: 58
      })
    }
  })

  return boundaries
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

const selectedX = computed({
  get: () => selectedNode.value ? Number(selectedNode.value.x) : 0,
  set: (v) => {
    if (!selectedNode.value) return
    updateNodePosition(selectedNode.value.id, v, selectedNode.value.y)
  }
})

const selectedY = computed({
  get: () => selectedNode.value ? Number(selectedNode.value.y) : 0,
  set: (v) => {
    if (!selectedNode.value) return
    updateNodePosition(selectedNode.value.id, selectedNode.value.x, v)
  }
})

const selectedLabelDx = computed({
  get: () => selectedNode.value ? Number(selectedNode.value.labelDx) : 0,
  set: (v) => {
    if (!selectedNode.value) return
    updateLabelOffset(selectedNode.value.id, v, selectedNode.value.labelDy)
  }
})

const selectedLabelDy = computed({
  get: () => selectedNode.value ? Number(selectedNode.value.labelDy) : 0,
  set: (v) => {
    if (!selectedNode.value) return
    updateLabelOffset(selectedNode.value.id, selectedNode.value.labelDx, v)
  }
})

const selectedName = computed({
  get: () => selectedNode.value?.name || '',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'name', String(v || '').trim() || '未命名地域')
  }
})

const selectedType = computed({
  get: () => selectedNode.value?.type || 'city',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'type', normalizeType(v))
  }
})

const selectedFaction = computed({
  get: () => selectedNode.value?.faction || '中立',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'faction', String(v || '').trim() || '中立')
  }
})

const selectedDanger = computed({
  get: () => selectedNode.value?.danger || '中',
  set: (v) => {
    if (!selectedNode.value) return
    const val = ['低', '中', '高'].includes(v) ? v : '中'
    updateNodeField(selectedNode.value.id, 'danger', val)
  }
})

const selectedDescription = computed({
  get: () => selectedNode.value?.description || '',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'description', String(v || ''))
  }
})

const selectedLinksText = computed({
  get: () => {
    if (!selectedNode.value) return ''
    return (selectedNode.value.links || [])
      .map((token) => resolveNodeByLink(token)?.name || token)
      .join('，')
  },
  set: (v) => {
    if (!selectedNode.value) return
    const tokens = String(v || '')
      .split(/[，,;；、\s]+/)
      .map((t) => t.trim())
      .filter(Boolean)
      .map((t) => resolveNodeByLink(t)?.id || t)
    updateNodeField(selectedNode.value.id, 'links', Array.from(new Set(tokens)))
  }
})

const selectedBoundaryText = computed({
  get: () => {
    if (!selectedNode.value) return ''
    const points = selectedNode.value.boundaryPoints || []
    return points.map((p) => `${p.x},${p.y}`).join('; ')
  },
  set: (v) => {
    if (!selectedNode.value) return
    const points = normalizeBoundaryPoints(v)
    updateNodeField(selectedNode.value.id, 'boundaryPoints', points)
  }
})

const scaleDistance = computed(() => {
  const base = Math.round((180 / zoom.value) / 10) * 10
  return Math.max(20, base)
})

const viewBox = computed(() => {
  const baseWidth = 1000
  const baseHeight = 520
  const width = baseWidth / zoom.value
  const height = baseHeight / zoom.value
  const x = (baseWidth - width) / 2
  const y = (baseHeight - height) / 2
  return `${x} ${y} ${width} ${height}`
})

const nodeColor = (node) => typeMeta[node.type]?.color || '#3b82f6'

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

function updateNodePosition(nodeId, nextX, nextY) {
  if (!Array.isArray(props.mapList)) return
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  const item = props.mapList[index]
  item.x = to1(clampX(nextX))
  item.y = to1(clampY(nextY))
}

function updateNodeField(nodeId, key, value) {
  if (!Array.isArray(props.mapList)) return
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  const item = props.mapList[index]
  item[key] = value
}

function updateLabelOffset(nodeId, nextDx, nextDy) {
  if (!Array.isArray(props.mapList)) return
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  const item = props.mapList[index]
  item.labelDx = to1(clampLabelDx(nextDx))
  item.labelDy = to1(clampLabelDy(nextDy))
}

function toSvgPoint(e) {
  const svg = mapSvgRef.value
  if (!svg) return null
  const point = svg.createSVGPoint()
  point.x = e.clientX
  point.y = e.clientY
  const ctm = svg.getScreenCTM()
  if (!ctm) return null
  return point.matrixTransform(ctm.inverse())
}

function startNodeDrag(node, e) {
  if (!editMode.value) return
  const p = toSvgPoint(e)
  if (!p) return
  draggingNodeId.value = node.id
  draggingLabelId.value = ''
  selectNode(node.id)
  dragOffsetX.value = p.x - node.x
  dragOffsetY.value = p.y - node.y
  window.addEventListener('mousemove', onDragMove)
  window.addEventListener('mouseup', stopDrag)
}

function startLabelDrag(node, e) {
  if (!editMode.value) return
  e.stopPropagation()
  const p = toSvgPoint(e)
  if (!p) return
  draggingLabelId.value = node.id
  draggingNodeId.value = ''
  selectNode(node.id)
  dragOffsetX.value = p.x - (node.x + node.labelDx)
  dragOffsetY.value = p.y - (node.y + node.labelDy)
  window.addEventListener('mousemove', onDragMove)
  window.addEventListener('mouseup', stopDrag)
}

function onDragMove(e) {
  const p = toSvgPoint(e)
  if (!p) return

  if (draggingNodeId.value) {
    updateNodePosition(draggingNodeId.value, p.x - dragOffsetX.value, p.y - dragOffsetY.value)
    return
  }

  if (draggingLabelId.value) {
    const node = nodeMap.value.get(draggingLabelId.value)
    if (!node) return
    updateLabelOffset(
      draggingLabelId.value,
      p.x - dragOffsetX.value - node.x,
      p.y - dragOffsetY.value - node.y
    )
  }
}

function stopDrag() {
  draggingNodeId.value = ''
  draggingLabelId.value = ''
  window.removeEventListener('mousemove', onDragMove)
  window.removeEventListener('mouseup', stopDrag)
}

function nudgeNode(dx, dy) {
  if (!selectedNode.value) return
  updateNodePosition(
    selectedNode.value.id,
    selectedNode.value.x + dx * nudgeStep.value,
    selectedNode.value.y + dy * nudgeStep.value
  )
}

function nudgeLabel(dx, dy) {
  if (!selectedNode.value) return
  updateLabelOffset(
    selectedNode.value.id,
    selectedNode.value.labelDx + dx * nudgeStep.value,
    selectedNode.value.labelDy + dy * nudgeStep.value
  )
}

function resetLabelOffset() {
  if (!selectedNode.value) return
  updateLabelOffset(
    selectedNode.value.id,
    defaultLabelDx(selectedNode.value),
    defaultLabelDy(selectedNode.value)
  )
}

function formatAxis(v) {
  const rounded = Math.round(v * 10) / 10
  return Number.isInteger(rounded) ? `${rounded}` : rounded.toFixed(1)
}

function formatLon(x) {
  const val = (Number(x) - 500) / 4
  return `${val >= 0 ? '东' : '西'}${formatAxis(Math.abs(val))}°`
}

function formatLat(y) {
  const val = (260 - Number(y)) / 4
  return `${val >= 0 ? '北' : '南'}${formatAxis(Math.abs(val))}°`
}

function formatCoord(node) {
  return `${formatLat(node.y)} · ${formatLon(node.x)}`
}

onBeforeUnmount(() => {
  stopDrag()
})
</script>

<template>
  <div class="map-layout">
    <div class="canvas-panel">
      <div class="toolbar">
        <div class="left">
          <el-tag type="info">星图沙盘（拟真模式）</el-tag>
          <el-switch v-model="showTerrain" inline-prompt active-text="地形" inactive-text="地形" />
          <el-switch v-model="showGrid" inline-prompt active-text="坐标" inactive-text="坐标" />
          <el-switch v-model="showBorders" inline-prompt active-text="边界" inactive-text="边界" />
          <el-switch v-model="showLinks" inline-prompt active-text="航线" inactive-text="航线" />
          <el-switch v-model="showLabels" inline-prompt active-text="地名" inactive-text="地名" />
          <el-switch v-model="editMode" inline-prompt active-text="精调" inactive-text="精调" />
        </div>
        <div class="right">
          <el-button size="small" @click="zoomOut">-</el-button>
          <span class="zoom-text">{{ Math.round(zoom * 100) }}%</span>
          <el-button size="small" @click="zoomIn">+</el-button>
          <el-button size="small" @click="resetZoom">重置</el-button>
        </div>
      </div>

      <div v-if="editMode" class="edit-tip">已开启精调：可拖拽地标，也可直接拖拽地名；完成后请点击页面右上角“保存当前编辑”。</div>

      <el-empty v-if="!normalizedNodes.length" description="暂无地图数据" />
      <svg v-else ref="mapSvgRef" class="map-svg" :viewBox="viewBox" preserveAspectRatio="xMidYMid meet">
        <defs>
          <linearGradient id="bg-grad" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stop-color="#cde2f2" />
            <stop offset="100%" stop-color="#d7ecd8" />
          </linearGradient>
          <pattern id="grid" width="50" height="50" patternUnits="userSpaceOnUse">
            <path d="M 50 0 L 0 0 0 50" fill="none" stroke="#8fa8bf" stroke-width="0.8" opacity="0.35" />
          </pattern>
          <pattern id="fine-grid" width="10" height="10" patternUnits="userSpaceOnUse">
            <path d="M 10 0 L 0 0 0 10" fill="none" stroke="#94a3b8" stroke-width="0.5" opacity="0.2" />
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
        <rect v-if="showGrid && editMode" x="0" y="0" width="1000" height="520" fill="url(#fine-grid)" />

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

        <text x="492" y="30" class="dir">北</text>
        <text x="492" y="510" class="dir">南</text>
        <text x="968" y="266" class="dir">东</text>
        <text x="22" y="266" class="dir">西</text>

        <g v-if="showBorders" class="boundary-layer">
          <template v-for="item in factionBoundaries" :key="`boundary-${item.faction}`">
            <path
              v-if="item.kind === 'polygon'"
              :d="item.path"
              :fill="item.fill"
              :stroke="item.stroke"
              stroke-width="2.2"
              stroke-dasharray="8 6"
              stroke-linejoin="round"
            />
            <line
              v-else-if="item.kind === 'line'"
              :x1="item.p1.x"
              :y1="item.p1.y"
              :x2="item.p2.x"
              :y2="item.p2.y"
              :stroke="item.stroke"
              stroke-width="2.2"
              stroke-dasharray="8 6"
            />
            <circle
              v-else-if="item.kind === 'circle'"
              :cx="item.center.x"
              :cy="item.center.y"
              :r="item.radius"
              :fill="item.fill"
              :stroke="item.stroke"
              stroke-width="2"
              stroke-dasharray="8 6"
            />
            <text
              :x="item.center.x"
              :y="item.center.y - 8"
              text-anchor="middle"
              class="boundary-label"
            >{{ item.faction }}势力边界</text>
          </template>
        </g>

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

        <g v-if="editMode && selectedNode" class="guide-cross">
          <line :x1="selectedNode.x" y1="0" :x2="selectedNode.x" y2="520" stroke="#334155" stroke-dasharray="4 4" stroke-opacity="0.35" />
          <line x1="0" :y1="selectedNode.y" x2="1000" :y2="selectedNode.y" stroke="#334155" stroke-dasharray="4 4" stroke-opacity="0.35" />
        </g>

        <g
          v-for="node in normalizedNodes"
          :key="node.id"
          class="node-group"
          @click="selectNode(node.id)"
          @mousedown.prevent="startNodeDrag(node, $event)"
        >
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
            :class="{ grab: editMode, grabbing: draggingNodeId === node.id }"
          />

          <g v-if="showLabels" @mousedown.prevent="startLabelDrag(node, $event)">
            <text :x="node.x + node.labelDx" :y="node.y + node.labelDy" class="label" :class="{ grab: editMode, grabbing: draggingLabelId === node.id }">{{ node.name }}</text>
            <text :x="node.x + node.labelDx" :y="node.y + node.labelDy + 16" class="sub-label">{{ formatCoord(node) }}</text>
          </g>
        </g>

        <g class="compass" transform="translate(914,78)">
          <circle cx="0" cy="0" r="28" fill="#f8fafc" stroke="#0f172a" stroke-width="1.5" />
          <polygon points="0,-23 6,0 0,-6 -6,0" fill="#dc2626" />
          <polygon points="0,23 6,0 0,6 -6,0" fill="#1e293b" />
          <text x="0" y="-33" text-anchor="middle" class="compass-text">北</text>
          <text x="0" y="40" text-anchor="middle" class="compass-text">南</text>
          <text x="34" y="4" text-anchor="middle" class="compass-text">东</text>
          <text x="-34" y="4" text-anchor="middle" class="compass-text">西</text>
        </g>

        <g class="scale" transform="translate(62,486)">
          <line x1="0" y1="0" x2="140" y2="0" stroke="#0f172a" stroke-width="2.2" />
          <line x1="0" y1="-6" x2="0" y2="6" stroke="#0f172a" stroke-width="2" />
          <line x1="70" y1="-6" x2="70" y2="6" stroke="#0f172a" stroke-width="2" />
          <line x1="140" y1="-6" x2="140" y2="6" stroke="#0f172a" stroke-width="2" />
          <text x="0" y="-10" class="scale-text">0</text>
          <text x="62" y="-10" class="scale-text">{{ Math.round(scaleDistance / 2) }}</text>
          <text x="130" y="-10" class="scale-text">{{ scaleDistance }} 千米</text>
        </g>
      </svg>

      <div class="legend">
        <span v-for="([type, meta]) in legendEntries" :key="type" class="legend-item">
          <i :style="{ background: meta.color }"></i>{{ meta.label }}
        </span>
      </div>
    </div>

    <div class="side-panel">
      <el-card v-if="selectedNode" shadow="never" class="edit-card">
        <template #header>
          <div class="edit-header">
            <span class="edit-title">编辑地域</span>
            <el-tag :color="nodeColor(selectedNode)" style="border:none;color:#fff" size="small">{{ selectedNode.typeLabel }}</el-tag>
          </div>
        </template>

        <el-form label-position="top" size="small" @submit.prevent>
          <el-form-item label="地域名称">
            <el-input v-model="selectedName" placeholder="请输入地域名称" clearable @change="ElMessage.success('已保存地域名称')" />
          </el-form-item>

          <el-form-item label="地域类型">
            <el-select v-model="selectedType" style="width:100%" @change="ElMessage.success('已保存地域类型')">
              <el-option v-for="opt in regionTypeOptions" :key="opt.value" :value="opt.value" :label="opt.label" />
            </el-select>
          </el-form-item>

          <el-form-item label="所属势力">
            <el-input v-model="selectedFaction" placeholder="如：青云宗 / 中立" clearable @change="ElMessage.success('已保存势力')" />
          </el-form-item>

          <el-form-item label="危险等级">
            <el-radio-group v-model="selectedDanger" @change="ElMessage.success('已保存危险等级')">
              <el-radio-button v-for="d in dangerOptions" :key="d" :value="d">{{ d }}</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="地域坐标">
            <div class="coord-editor">
              <el-input-number v-model="selectedX" :min="MAP_MIN_X" :max="MAP_MAX_X" :step="1" controls-position="right" />
              <el-input-number v-model="selectedY" :min="MAP_MIN_Y" :max="MAP_MAX_Y" :step="1" controls-position="right" />
            </div>
          </el-form-item>

          <el-form-item label="地名显示偏移">
            <div class="coord-editor">
              <el-input-number v-model="selectedLabelDx" :min="LABEL_DX_MIN" :max="LABEL_DX_MAX" :step="1" controls-position="right" />
              <el-input-number v-model="selectedLabelDy" :min="LABEL_DY_MIN" :max="LABEL_DY_MAX" :step="1" controls-position="right" />
            </div>
          </el-form-item>

          <el-form-item label="关联航线（输入其他地域名称，多个用中文顿号分隔）">
            <el-input v-model="selectedLinksText" type="textarea" :rows="2" placeholder="如：青云峰、天魔岭" @blur="ElMessage.success('已保存关联航线')" />
          </el-form-item>

          <el-form-item label="地域边界点（格式：x,y;x,y;...）">
            <el-input v-model="selectedBoundaryText" type="textarea" :rows="2" placeholder="120,180;220,210;..." @blur="ElMessage.success('已保存边界点')" />
          </el-form-item>

          <el-form-item label="地域详情描述">
            <el-input v-model="selectedDescription" type="textarea" :rows="3" placeholder="请输入该地域的详细描述..." @blur="ElMessage.success('已保存地域描述')" />
          </el-form-item>
        </el-form>

        <div class="edit-tip-inline">
          <el-icon><InfoFilled /></el-icon>
          提示：修改后会实时同步到地图画布，点右上角「保存当前编辑」后生效。
        </div>
      </el-card>

      <el-card shadow="never" style="margin-top: 12px">
        <template #header>
          <span>地名索引（共 {{ normalizedNodes.length }} 个）</span>
        </template>
        <el-scrollbar max-height="360px">
          <div
            v-for="node in normalizedNodes"
            :key="node.id"
            class="node-row"
            :class="{ active: selectedId === node.id }"
            @click="selectNode(node.id)"
          >
            <i :style="{ background: nodeColor(node) }"></i>
            <span class="node-name">{{ node.name }}</span>
            <span class="node-faction">{{ node.faction }}</span>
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
.edit-tip {
  margin-bottom: 8px;
  padding: 6px 10px;
  font-size: 12px;
  color: #334155;
  background: #eef6ff;
  border: 1px solid #bfdbfe;
  border-radius: 8px;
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
.grab { cursor: grab; }
.grabbing { cursor: grabbing; }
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
.boundary-layer {
  pointer-events: none;
}
.boundary-label {
  font-size: 11px;
  font-weight: 700;
  fill: #334155;
  paint-order: stroke;
  stroke: rgba(255, 255, 255, 0.92);
  stroke-width: 3px;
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
.edit-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.edit-title {
  font-weight: 700;
  color: #0f172a;
  font-size: 14px;
}
.edit-card :deep(.el-card__header) {
  padding: 10px 14px;
  background: #f8fafc;
  border-bottom: 1px solid #e2e8f0;
}
.edit-card :deep(.el-form-item) {
  margin-bottom: 10px;
}
.edit-card :deep(.el-form-item__label) {
  font-size: 12px;
  color: #475569;
  font-weight: 600;
  padding-bottom: 4px !important;
}
.edit-tip-inline {
  margin-top: 8px;
  padding: 6px 10px;
  font-size: 11px;
  color: #64748b;
  background: #f8fafc;
  border-radius: 6px;
  display: flex;
  align-items: flex-start;
  gap: 6px;
  line-height: 1.5;
}
.edit-tip-inline .el-icon {
  flex-shrink: 0;
  margin-top: 1px;
}
.node-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.node-faction {
  font-size: 11px;
  color: #94a3b8;
  margin-left: 6px;
  flex-shrink: 0;
}
.field {
  margin-bottom: 8px;
  color: #334155;
}
.coord-editor {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.nudge-wrap {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.nudge-pad {
  display: grid;
  grid-template-columns: repeat(4, auto);
  gap: 6px;
}
.desc {
  margin-top: 10px;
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
