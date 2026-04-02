<script setup>
const props = defineProps({
  mapList: { type: Array, default: () => [] }
})
</script>

<template>
  <div class="map-wrap">
    <svg viewBox="0 0 800 320" class="map-svg">
      <rect x="10" y="10" width="780" height="300" fill="#e0f2fe" stroke="#38bdf8" />
      <g v-for="(item, index) in mapList" :key="index">
        <circle :cx="120 + (index % 5) * 140" :cy="80 + Math.floor(index / 5) * 120" r="14" fill="#f97316" />
        <text :x="145 + (index % 5) * 140" :y="85 + Math.floor(index / 5) * 120" font-size="14" fill="#0f172a">
          {{ item.region }}
        </text>
      </g>
    </svg>
    <el-timeline>
      <el-timeline-item v-for="(item, index) in mapList" :key="index" :timestamp="item.region">
        {{ item.feature }}
      </el-timeline-item>
    </el-timeline>
  </div>
</template>

<style scoped>
.map-wrap { display: grid; gap: 16px; }
.map-svg { width: 100%; border-radius: 8px; border: 1px solid #d1d5db; background: #fff; }
</style>
