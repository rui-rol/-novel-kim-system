<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, onUnmounted, ref, watch } from 'vue'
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

// ===================== 撤销/重做历史栈 =====================
const MAX_HISTORY = 50
const undoStack = ref([])
const redoStack = ref([])

// ===================== 鹰眼/小地图 =====================
const showEagleEye = ref(true)
const eagleEyeRef = ref(null)
const eagleSize = 160   // 小地图画布尺寸
const eaglePadding = 8

// ===================== 视口拖拽平移 =====================
const isPanning = ref(false)
const panStart = ref({ x: 0, y: 0 })
const panBaseZoom = ref(1)
const panTranslate = ref({ x: 0, y: 0 })  // 累积平移补偿

// ===================== 标签自动避让 =====================
const showAutoLabel = ref(true)

// ===================== 河流/道路数据(来自节点扩展字段)=====================
const showRivers = ref(true)
const showRoads = ref(true)
const showClimate = ref(false)

// ===================== 地形/气候元数据 =====================
const terrainMeta = {
  plain:    { color: '#b5d99c', label: '平原',     icon: 'grass' },
  mountain: { color: '#8b7355', label: '山脉',     icon: 'mountain' },
  forest:   { color: '#2d6a4f', label: '森林',     icon: 'tree' },
  desert:   { color: '#e9c46a', label: '沙漠',     icon: 'sand' },
  swamp:    { color: '#5a7a6b', label: '沼泽',     icon: 'swamp' },
  ocean:    { color: '#1d4e89', label: '海域',     icon: 'wave' },
  lake:     { color: '#5e99b5', label: '湖泊',     icon: 'drop' },
  volcano:  { color: '#c0392b', label: '火山',     icon: 'fire' }
}

const climateMeta = {
  temperate: { label: '温带',  badge: 'info' },
  tropical:  { label: '热带',  badge: 'warning' },
  arid:      { label: '干旱',  badge: 'danger' },
  polar:     { label: '极寒',  badge: '' },
  subtropical: { label: '亚热带', badge: 'success' }
}

const typeMeta = {
  capital:  { color: '#f97316', label: '都城' },
  city:     { color: '#0ea5e9', label: '城市' },
  fortress: { color: '#ef4444', label: '要塞' },
  wild:     { color: '#22c55e', label: '荒野' },
  ruin:     { color: '#a855f7', label: '遗迹' },
  port:     { color: '#14b8a6', label: '港口' },
  sect:     { color: '#7c3aed', label: '宗门' },   // 新增宗门类型
  secret:   { color: '#374151', label: '秘境' }    // 新增秘境类型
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
  { value: 'capital',  label: '都城' },
  { value: 'city',     label: '城市' },
  { value: 'fortress', label: '要塞' },
  { value: 'wild',     label: '荒野' },
  { value: 'ruin',     label: '遗迹' },
  { value: 'port',     label: '港口' },
  { value: 'sect',     label: '宗门' },
  { value: 'secret',   label: '秘境' }
]

const terrainOptions = [
  { value: 'plain',    label: '平原' },
  { value: 'mountain', label: '山脉' },
  { value: 'forest',   label: '森林' },
  { value: 'desert',   label: '沙漠' },
  { value: 'swamp',    label: '沼泽' },
  { value: 'ocean',    label: '海域' },
  { value: 'lake',     label: '湖泊' },
  { value: 'volcano',  label: '火山' }
]

const climateOptions = [
  { value: 'temperate',   label: '温带' },
  { value: 'tropical',    label: '热带' },
  { value: 'arid',        label: '干旱' },
  { value: 'polar',       label: '极寒' },
  { value: 'subtropical', label: '亚热带' }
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

// ===================== 地形符号 SVG path 生成 =====================
function terrainSymbol(type, cx, cy, size = 18) {
  const half = size / 2
  switch (type) {
    case 'mountain': {
      return {
        d: `M ${cx} ${cy - half} L ${cx + half} ${cy + half * 0.6} L ${cx - half} ${cy + half * 0.6} Z`,
        fill: '#8b7355'
      }
    }
    case 'forest': {
      const s = half * 0.5
      return {
        d: `M ${cx} ${cy - s * 1.6} L ${cx + s} ${cy + s * 0.5} Z M ${cx - s * 0.5} ${cy - s * 0.2} L ${cx + s * 0.5} ${cy + s * 0.9} Z M ${cx + s * 0.25} ${cy + s * 0.2} L ${cx + s * 0.85} ${cy + s * 0.9} Z`,
        fill: '#2d6a4f'
      }
    }
    case 'lake':
    case 'ocean': {
      return {
        d: `M ${cx - half} ${cy} Q ${cx - half * 0.3} ${cy - half * 0.45} ${cx} ${cy} Q ${cx + half * 0.3} ${cy + half * 0.45} ${cx + half} ${cy}`,
        fill: 'none',
        stroke: type === 'lake' ? '#5e99b5' : '#1d4e89',
        strokeWidth: 2
      }
    }
    case 'desert': {
      return {
        d: `M ${cx - half} ${cy + half * 0.3} Q ${cx - half * 0.3} ${cy - half * 0.4} ${cx} ${cy + half * 0.2} Q ${cx + half * 0.3} ${cy - half * 0.5} ${cx + half} ${cy + half * 0.3}`,
        fill: 'none', stroke: '#c9a84c', strokeWidth: 1.5
      }
    }
    case 'volcano': {
      return {
        d: `M ${cx} ${cy - half * 1.2} L ${cx + half} ${cy + half * 0.6} L ${cx - half} ${cy + half * 0.6} Z`,
        fill: '#8b4513'
      }
    }
    case 'swamp': {
      const s = half * 0.45
      return {
        d: `M ${cx - s} ${cy + s} Q ${cx - s} ${cy - half * 0.5} ${cx - s * 0.4} ${cy - half * 0.9} M ${cx} ${cy + s} Q ${cx} ${cy - half * 0.3} ${cx} ${cy - half * 0.8} M ${cx + s} ${cy + s} Q ${cx + s} ${cy - half * 0.5} ${cx + s * 0.4} ${cy - half * 0.9}`,
        fill: 'none', stroke: '#4a7c6f', strokeWidth: 1.5
      }
    }
    default:
      return null
  }
}

// ===================== 标签自动避让(力导向算法)=====================
function autoLabelOffsets(nodes) {
  if (!showAutoLabel.value) return {}
  const offsets = {}
  const MIN_DIST = 55

  nodes.forEach((n) => {
    offsets[n.id] = { dx: defaultLabelDx(n), dy: defaultLabelDy(n) }
  })

  for (let iter = 0; iter < 10; iter++) {
    let moved = false
    for (let i = 0; i < nodes.length; i++) {
      for (let j = i + 1; j < nodes.length; j++) {
        const a = nodes[i], b = nodes[j]
        const oxA = offsets[a.id]?.dx ?? defaultLabelDx(a)
        const oyA = offsets[a.id]?.dy ?? defaultLabelDy(a)
        const oxB = offsets[b.id]?.dx ?? defaultLabelDx(b)
        const oyB = offsets[b.id]?.dy ?? defaultLabelDy(b)
        const ax = a.x + oxA, ay = a.y + oyA
        const bx = b.x + oxB, by = b.y + oyB
        const dx = bx - ax, dy = by - ay
        const dist = Math.sqrt(dx * dx + dy * dy)
        if (dist < MIN_DIST && dist > 0.1) {
          const push = (MIN_DIST - dist) / 2
          const nx = dx / dist, ny = dy / dist
          offsets[a.id].dx = clampLabelDx(offsets[a.id].dx - nx * push)
          offsets[a.id].dy = clampLabelDy(offsets[a.id].dy - ny * push)
          offsets[b.id].dx = clampLabelDx(offsets[b.id].dx + nx * push)
          offsets[b.id].dy = clampLabelDy(offsets[b.id].dy + ny * push)
          moved = true
        }
      }
    }
    if (!moved) break
  }
  return offsets
}

// 注意:不再单独作为 computed,避免与 normalizedNodes 循环依赖
// autoOffset 计算逻辑已内联到 normalizedNodes 中
const autoOffsets = computed(() => {
  // 仅作模板兼容引用,内部不再被 normalizedNodes 调用
  return autoLabelOffsets(normalizedNodes.value)
})

// ===================== 河流/道路 computed =====================
const riversData = computed(() => {
  if (!showRivers.value) return []
  const result = [], resolved = new Set()
  normalizedNodes.value.forEach((node) => {
    ;(node.rivers || []).forEach((river) => {
      const targetId = typeof river === 'string' ? river : river.targetId
      const label = typeof river === 'object' ? (river.label || '河流') : '河流'
      const key = [node.id, targetId].sort().join('::')
      if (resolved.has(key)) return
      resolved.add(key)
      const target = normalizedNodes.value.find((n) => n.id === targetId)
      if (!target) return
      result.push({ source: node, target, label })
    })
  })
  return result
})

const roadsData = computed(() => {
  if (!showRoads.value) return []
  const result = [], resolved = new Set()
  normalizedNodes.value.forEach((node) => {
    ;(node.roads || []).forEach((road) => {
      const targetId = typeof road === 'string' ? road : road.targetId
      const label = typeof road === 'object' ? (road.label || '道路') : '道路'
      const key = [node.id, targetId].sort().join('::')
      if (resolved.has(key)) return
      resolved.add(key)
      const target = normalizedNodes.value.find((n) => n.id === targetId)
      if (!target) return
      result.push({ source: node, target, label })
    })
  })
  return result
})

// ===================== 视口计算 =====================
const MAP_W = 1000
const MAP_H = 520

const currentViewBox = computed(() => {
  const z = zoom.value
  const w = MAP_W / z
  const h = MAP_H / z
  const tx = panTranslate.value.x / z
  const ty = panTranslate.value.y / z
  const x = (MAP_W - w) / 2 + tx
  const y = (MAP_H - h) / 2 + ty
  return { x, y, w, h }
})

const eagleViewport = computed(() => {
  const vb = currentViewBox.value
  return { rx: vb.x / MAP_W, ry: vb.y / MAP_H, rw: vb.w / MAP_W, rh: vb.h / MAP_H }
})

const eagleNodes = computed(() => {
  const es = eagleSize - eaglePadding * 2
  return normalizedNodes.value.map((n) => ({
    id: n.id,
    ex: eaglePadding + (n.x / MAP_W) * es,
    ey: eaglePadding + (n.y / MAP_H) * es,
    color: typeMeta[n.type]?.color || '#64748b'
  }))
})

function eagleClick(e) {
  if (!eagleEyeRef.value) return
  const rect = eagleEyeRef.value.getBoundingClientRect()
  const ex = (e.clientX - rect.left) / rect.width
  const ey = (e.clientY - rect.top) / rect.height
  const vb = currentViewBox.value
  panTranslate.value = {
    x: (ex - 0.5) * vb.w * zoom.value,
    y: (ey - 0.5) * vb.h * zoom.value
  }
}

// ===================== 撤销/重做 =====================
function snapshotMap() {
  if (!Array.isArray(props.mapList)) return
  const snap = JSON.parse(JSON.stringify(props.mapList))
  undoStack.value.push(snap)
  if (undoStack.value.length > MAX_HISTORY) undoStack.value.shift()
  redoStack.value = []
}

function undo() {
  if (!undoStack.value.length || !Array.isArray(props.mapList)) return
  redoStack.value.push(JSON.parse(JSON.stringify(props.mapList)))
  const prev = undoStack.value.pop()
  props.mapList.splice(0, props.mapList.length, ...prev)
  ElMessage.success('已撤销')
}

function redo() {
  if (!redoStack.value.length || !Array.isArray(props.mapList)) return
  undoStack.value.push(JSON.parse(JSON.stringify(props.mapList)))
  const next = redoStack.value.pop()
  props.mapList.splice(0, props.mapList.length, ...next)
  ElMessage.success('已重做')
}

// 键盘快捷键
function onKeyDown(e) {
  if ((e.ctrlKey || e.metaKey) && e.key === 'z' && !e.shiftKey) { e.preventDefault(); undo() }
  if ((e.ctrlKey || e.metaKey) && (e.key === 'y' || (e.key === 'z' && e.shiftKey))) { e.preventDefault(); redo() }
}

onMounted(() => window.addEventListener('keydown', onKeyDown))
onUnmounted(() => window.removeEventListener('keydown', onKeyDown))

// ===================== 节点操作统一入口(带历史记录)=====================
function updateNodeField(nodeId, key, value) {
  if (!Array.isArray(props.mapList)) return
  snapshotMap()
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  props.mapList[index][key] = value
}

function updateNodePosition(nodeId, nextX, nextY) {
  if (!Array.isArray(props.mapList)) return
  snapshotMap()
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  props.mapList[index].x = to1(clampX(nextX))
  props.mapList[index].y = to1(clampY(nextY))
}

function updateLabelOffset(nodeId, nextDx, nextDy) {
  if (!Array.isArray(props.mapList)) return
  snapshotMap()
  const index = props.mapList.findIndex((item, idx) => getNodeId(item, idx) === nodeId)
  if (index < 0) return
  props.mapList[index].labelDx = to1(clampLabelDx(nextDx))
  props.mapList[index].labelDy = to1(clampLabelDy(nextDy))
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
    // 扩展字段:地形/气候
    const terrain = item.terrain || 'plain'
    const climate = item.climate || 'temperate'
    // 河流关联(格式:[{targetId, label}])
    const rivers = Array.isArray(item.rivers) ? item.rivers : []
    // 道路关联
    const roads = Array.isArray(item.roads) ? item.roads : []
    // 威力范四（群域蓍四，默认1.0，值越大势力圈越大）
    const range = Number.isFinite(Number(item.range)) ? Math.max(0.5, Math.min(3, Number(item.range))) : 1.0

    const baseNode = { id, name, description, x, y, level, type, faction, danger, links, boundaryPoints, terrain, climate, rivers, roads, range, rawIndex: index }
    // 优先用用户手动偏移,否则用默认偏移(避让逻辑通过 terrainSymbols / showAutoLabel 开关控制)
    const userDx = Number.isFinite(Number(item.labelDx)) ? Number(item.labelDx) : null
    const userDy = Number.isFinite(Number(item.labelDy)) ? Number(item.labelDy) : null
    const labelDx = userDx !== null ? userDx : defaultLabelDx(baseNode)
    const labelDy = userDy !== null ? userDy : defaultLabelDy(baseNode)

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

// 地形符号(山脉/森林等 SVG 图形)
const terrainSymbols = computed(() => {
  if (!showTerrain.value) return []
  return normalizedNodes.value
    .map((node) => {
      const sym = terrainSymbol(node.terrain || 'plain', node.x, node.y - nodeRadius(node) - 14, 16)
      return sym ? { id: node.id + '-sym', ...sym, nodeId: node.id } : null
    })
    .filter(Boolean)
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

    // 取节点 range 平均值作为势力圈扩张系数
    const avgRange = nodes.reduce((sum, n) => sum + (n.range || 1.0), 0) / nodes.length

    const stroke = factionColor(faction)
    const fill = hexToRgba(stroke, 0.09)

    if (points.length >= 3) {
      const hull = expandPolygon(convexHull(points), 1.0 + (avgRange - 1.0) * 0.4)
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
      const midX = (points[0].x + points[1].x) / 2
      const midY = (points[0].y + points[1].y) / 2
      const radius = Math.round(58 * avgRange)
      boundaries.push({
        faction,
        kind: 'circle',
        stroke,
        fill,
        center: { x: midX, y: midY },
        radius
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
        radius: Math.round(58 * avgRange)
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

const selectedTerrain = computed({
  get: () => selectedNode.value?.terrain || 'plain',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'terrain', String(v || 'plain'))
  }
})

const selectedClimate = computed({
  get: () => selectedNode.value?.climate || 'temperate',
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'climate', String(v || 'temperate'))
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

const selectedRange = computed({
  get: () => selectedNode.value?.range ?? 1.0,
  set: (v) => {
    if (!selectedNode.value) return
    updateNodeField(selectedNode.value.id, 'range', Math.max(0.5, Math.min(3, Number(v))))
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
      .join(',')
  },
  set: (v) => {
    if (!selectedNode.value) return
    const tokens = String(v || '')
      .split(/[,,;;、\s]+/)
      .map((t) => t.trim())
      .filter(Boolean)
      .map((t) => resolveNodeByLink(t)?.id || t)
    updateNodeField(selectedNode.value.id, 'links', Array.from(new Set(tokens)))
  }
})

// 河流文本(格式:targetId:河名,多行)
const selectedRiversText = computed({
  get: () => {
    if (!selectedNode.value) return ''
    return (selectedNode.value.rivers || []).map((r) => {
      if (typeof r === 'string') return r
      return `${r.targetId || ''}:${r.label || '河流'}`
    }).join('\n')
  },
  set: (v) => {
    if (!selectedNode.value) return
    const lines = String(v || '').split('\n').filter(Boolean)
    const rivers = lines.map((line) => {
      const [targetId, label = '河流'] = line.split(':')
      return { targetId: targetId.trim(), label: label.trim() }
    }).filter((r) => r.targetId)
    updateNodeField(selectedNode.value.id, 'rivers', rivers)
  }
})

// 道路文本(格式:targetId:路名,多行)
const selectedRoadsText = computed({
  get: () => {
    if (!selectedNode.value) return ''
    return (selectedNode.value.roads || []).map((r) => {
      if (typeof r === 'string') return r
      return `${r.targetId || ''}:${r.label || '道路'}`
    }).join('\n')
  },
  set: (v) => {
    if (!selectedNode.value) return
    const lines = String(v || '').split('\n').filter(Boolean)
    const roads = lines.map((line) => {
      const [targetId, label = '道路'] = line.split(':')
      return { targetId: targetId.trim(), label: label.trim() }
    }).filter((r) => r.targetId)
    updateNodeField(selectedNode.value.id, 'roads', roads)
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

// 双击 SVG 空白处添加新节点
function onSvgDoubleClick(e) {
  if (!editMode.value) return
  if (!Array.isArray(props.mapList)) return
  const p = toSvgPoint(e)
  if (!p) return
  // 检查是否点在了已有节点附近
  const tooClose = normalizedNodes.value.some((n) => {
    const dx = n.x - p.x, dy = n.y - p.y
    return Math.sqrt(dx * dx + dy * dy) < 40
  })
  if (tooClose) {
    ElMessage.warning('此处已有节点,请选择空白区域')
    return
  }
  snapshotMap()
  const id = `node-${Date.now()}`
  const name = `新地域${normalizedNodes.value.length + 1}`
  const newNode = {
    id,
    name,
    x: to1(clampX(p.x)),
    y: to1(clampY(p.y)),
    type: 'city',
    faction: '中立',
    danger: '中',
    terrain: 'plain',
    climate: 'temperate',
    level: 2,
    description: '新地域描述',
    links: [],
    rivers: [],
    roads: []
  }
  props.mapList.push(newNode)
  nextTick(() => selectNode(id))
  ElMessage.success(`已添加地域:${name}`)
}

// 添加节点函数(供外部调用或按钮触发)
function addNode(options = {}) {
  if (!Array.isArray(props.mapList)) return
  snapshotMap()
  const id = `node-${Date.now()}`
  const name = options.name || `新地域${normalizedNodes.value.length + 1}`
  const x = options.x ?? to1(100 + Math.random() * 800)
  const y = options.y ?? to1(100 + Math.random() * 320)
  const newNode = {
    id,
    name,
    x,
    y,
    type: options.type || 'city',
    faction: options.faction || '中立',
    danger: options.danger || '中',
    terrain: options.terrain || 'plain',
    climate: options.climate || 'temperate',
    level: options.level || 2,
    description: options.description || '地域描述',
    links: options.links || [],
    rivers: options.rivers || [],
    roads: options.roads || []
  }
  props.mapList.push(newNode)
  nextTick(() => selectNode(id))
  return id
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
          <el-tag type="info">星图沙盘(拟真模式)</el-tag>
          <el-switch v-model="showTerrain" inline-prompt active-text="地形" inactive-text="地形" />
          <el-switch v-model="showGrid" inline-prompt active-text="坐标" inactive-text="坐标" />
          <el-switch v-model="showBorders" inline-prompt active-text="边界" inactive-text="边界" />
          <el-switch v-model="showLinks" inline-prompt active-text="航线" inactive-text="航线" />
          <el-switch v-model="showRivers" inline-prompt active-text="河流" inactive-text="河流" />
          <el-switch v-model="showRoads" inline-prompt active-text="道路" inactive-text="道路" />
          <el-switch v-model="showLabels" inline-prompt active-text="地名" inactive-text="地名" />
          <el-switch v-model="showClimate" inline-prompt active-text="气候" inactive-text="气候" />
          <el-switch v-model="editMode" inline-prompt active-text="精调" inactive-text="精调" />
          <el-switch v-model="showAutoLabel" inline-prompt active-text="避让" inactive-text="避让" />
          <el-switch v-model="showEagleEye" inline-prompt active-text="鹰眼" inactive-text="鹰眼" />
        </div>
        <div class="right">
          <el-button size="small" type="primary" plain @click="addNode()" title="在地图空白区域添加新节点">
            + 添加节点
          </el-button>
          <el-button size="small" @click="undo" :disabled="!undoStack.length" title="撤销 Ctrl+Z">↩</el-button>
          <el-button size="small" @click="redo" :disabled="!redoStack.length" title="重做 Ctrl+Y">↪</el-button>
          <el-button size="small" @click="zoomOut">-</el-button>
          <span class="zoom-text">{{ Math.round(zoom * 100) }}%</span>
          <el-button size="small" @click="zoomIn">+</el-button>
          <el-button size="small" @click="resetZoom">重置</el-button>
        </div>
      </div>

      <div v-if="editMode" class="edit-tip">已开启精调：可拖拽地标，也可直接拖拽地名；双击地图空白处可添加新节点；完成后请点击页面右上角"保存当前编辑"。</div>

      <el-empty v-if="!normalizedNodes.length" description="暂无地图数据,请先切换到「构思」标签页生成" />
      <svg
        v-else
        ref="mapSvgRef"
        class="map-svg"
        :viewBox="viewBox"
        preserveAspectRatio="xMidYMid meet"
        @dblclick="onSvgDoubleClick"
        :class="{ 'edit-cursor': editMode }"
      >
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

        <!-- 河流层 -->
        <g v-if="showRivers">
          <template v-for="(river, index) in riversData" :key="`river-${index}`">
            <path
              :d="`M ${river.source.x} ${river.source.y} Q ${(river.source.x + river.target.x) / 2 + 20} ${(river.source.y + river.target.y) / 2 - 30} ${river.target.x} ${river.target.y}`"
              fill="none"
              stroke="#1d6fa4"
              stroke-width="3"
              stroke-linecap="round"
              opacity="0.75"
            />
            <text
              :x="(river.source.x + river.target.x) / 2 + 8"
              :y="(river.source.y + river.target.y) / 2 - 8"
              class="route-label"
            >{{ river.label }}</text>
          </template>
        </g>

        <!-- 道路层 -->
        <g v-if="showRoads">
          <template v-for="(road, index) in roadsData" :key="`road-${index}`">
            <line
              :x1="road.source.x"
              :y1="road.source.y"
              :x2="road.target.x"
              :y2="road.target.y"
              stroke="#8b6914"
              stroke-width="2"
              stroke-dasharray="12 6"
              stroke-linecap="round"
              opacity="0.7"
            />
            <text
              :x="(road.source.x + road.target.x) / 2"
              :y="(road.source.y + road.target.y) / 2 - 6"
              class="route-label"
            >{{ road.label }}</text>
          </template>
        </g>

        <!-- 气候标签层 -->
        <g v-if="showClimate">
          <text
            v-for="node in normalizedNodes"
            :key="`clim-${node.id}`"
            :x="node.x + nodeRadius(node) + 10"
            :y="node.y - nodeRadius(node) - 6"
            class="climate-tag"
          >{{ climateMeta[node.climate]?.label || '' }}</text>
        </g>

        <!-- 地形符号层 -->
        <g v-if="showTerrain">
          <template v-for="sym in terrainSymbols" :key="sym.id">
            <path :d="sym.d" :fill="sym.fill" opacity="0.85" />
            <path v-if="sym.extra" :d="sym.extra.d" :fill="sym.extra.fill" :stroke="sym.extra.stroke" :stroke-width="sym.extra.strokeWidth" />
          </template>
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

        <!-- 鹰眼/小地图 -->
        <g v-if="showEagleEye" class="eagle-eye" transform="translate(820,390)">
          <rect x="-8" y="-8" :width="eagleSize + 16" :height="eagleSize + 16" rx="8" fill="#f8fafc" stroke="#0f172a" stroke-width="1.5" opacity="0.92" />
          <!-- 小地图背景 -->
          <rect :x="eaglePadding - 4" :y="eaglePadding - 4" :width="eagleSize - eaglePadding * 2 + 8" :height="eagleSize - eaglePadding * 2 + 8" fill="#e2e8f0" rx="4" />
          <!-- 小地图节点 -->
          <circle
            v-for="en in eagleNodes"
            :key="en.id"
            :cx="en.ex"
            :cy="en.ey"
            r="3"
            :fill="en.color"
            opacity="0.85"
          />
          <!-- 视口指示器 -->
          <rect
            :x="eaglePadding + eagleViewport.rx * (eagleSize - eaglePadding * 2)"
            :y="eaglePadding + eagleViewport.ry * (eagleSize - eaglePadding * 2)"
            :width="eagleViewport.rw * (eagleSize - eaglePadding * 2)"
            :height="eagleViewport.rh * (eagleSize - eaglePadding * 2)"
            fill="none"
            stroke="#0f172a"
            stroke-width="1.5"
            rx="2"
          />
          <!-- 点击热区 -->
          <rect
            :x="eaglePadding"
            :y="eaglePadding"
            :width="eagleSize - eaglePadding * 2"
            :height="eagleSize - eaglePadding * 2"
            fill="transparent"
            style="cursor: pointer"
            @click="eagleClick"
          />
          <text :x="eagleSize / 2" :y="-14" text-anchor="middle" class="eagle-label">鹰眼</text>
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
            <el-input v-model="selectedFaction" placeholder="如:青云宗 / 中立" clearable @change="ElMessage.success('已保存势力')" />
          </el-form-item>

          <el-form-item label="地形">
            <el-select v-model="selectedTerrain" style="width:100%" @change="ElMessage.success('已保存地形')">
              <el-option v-for="opt in terrainOptions" :key="opt.value" :value="opt.value" :label="opt.label" />
            </el-select>
          </el-form-item>

          <el-form-item label="气候">
            <el-select v-model="selectedClimate" style="width:100%" @change="ElMessage.success('已保存气候')">
              <el-option v-for="opt in climateOptions" :key="opt.value" :value="opt.value" :label="opt.label" />
            </el-select>
          </el-form-item>

          <el-form-item label="危险等级">
            <el-radio-group v-model="selectedDanger" @change="ElMessage.success('已保存危险等级')">
              <el-radio-button v-for="d in dangerOptions" :key="d" :value="d">{{ d }}</el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="威力范四">
            <div style="display:flex;align-items:center;gap:8px">
              <el-slider v-model="selectedRange" :min="0.5" :max="3" :step="0.1" :show-tooltip="true" style="flex:1" @change="ElMessage.success('已保存威力范四')" />
              <span style="min-width:40px;font-size:12px;color:#64748b">{{ selectedRange }}x</span>
            </div>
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

          <el-form-item label="关联航线(输入其他地域名称,多个用中文顿号分隔)">
            <el-input v-model="selectedLinksText" type="textarea" :rows="2" placeholder="如:青云峰、天魔岭" @blur="ElMessage.success('已保存关联航线')" />
          </el-form-item>

          <el-form-item label="河流关联(格式:目标ID:河名,多个用换行分隔)">
            <el-input v-model="selectedRiversText" type="textarea" :rows="2" placeholder="如:frontier:边境河" @blur="ElMessage.success('已保存河流')" />
          </el-form-item>

          <el-form-item label="道路关联(格式:目标ID:路名,多个用换行分隔)">
            <el-input v-model="selectedRoadsText" type="textarea" :rows="2" placeholder="如:capital:御道" @blur="ElMessage.success('已保存道路')" />
          </el-form-item>

          <el-form-item label="地域边界点(格式:x,y;x,y;...)">
            <el-input v-model="selectedBoundaryText" type="textarea" :rows="2" placeholder="120,180;220,210;..." @blur="ElMessage.success('已保存边界点')" />
          </el-form-item>

          <el-form-item label="地域详情描述">
            <el-input v-model="selectedDescription" type="textarea" :rows="3" placeholder="请输入该地域的详细描述..." @blur="ElMessage.success('已保存地域描述')" />
          </el-form-item>
        </el-form>

        <div class="edit-tip-inline">
          <el-icon><InfoFilled /></el-icon>
          提示:修改后会实时同步到地图画布,点右上角「保存当前编辑」后生效。
        </div>
      </el-card>

      <el-card shadow="never" style="margin-top: 12px">
        <template #header>
          <span>地名索引(共 {{ normalizedNodes.length }} 个)</span>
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
.edit-cursor { cursor: crosshair; }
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
.route-label {
  font-size: 9px;
  fill: #1d6fa4;
  font-weight: 600;
  paint-order: stroke;
  stroke: rgba(255,255,255,0.9);
  stroke-width: 2.5px;
}
.climate-tag {
  font-size: 9px;
  fill: #475569;
  font-weight: 500;
  paint-order: stroke;
  stroke: rgba(255,255,255,0.88);
  stroke-width: 2px;
}
.eagle-eye {
  pointer-events: all;
}
.eagle-label {
  font-size: 10px;
  fill: #475569;
  font-weight: 700;
}
@media (max-width: 1180px) {
  .map-layout {
    grid-template-columns: 1fr;
  }
}
</style>
