<script setup lang="ts">
import { computed } from 'vue'
import type { TrendPoint } from '@/types/chart'

const props = withDefaults(
  defineProps<{
    points: TrendPoint[]
    color?: string
    height?: number
  }>(),
  {
    color: '#5b5bd6',
    height: 220
  }
)

const gradientId = `trend-${Math.random().toString(36).slice(2, 9)}`

const coords = computed(() => {
  const list = props.points
  const max = Math.max(1, Math.ceil(Math.max(...list.map((point) => point.value), 0) * 1.2))
  return list.map((point, index) => {
    const x = list.length === 1 ? 50 : 4 + (index / (list.length - 1)) * 92
    const y = 92 - (Math.max(0, point.value) / max) * 84
    return { x, y }
  })
})

const linePath = computed(() =>
  coords.value.map((coord, index) => `${index === 0 ? 'M' : 'L'}${coord.x.toFixed(2)} ${coord.y.toFixed(2)}`).join(' ')
)

const areaPath = computed(() => {
  if (coords.value.length === 0) return ''
  const first = coords.value[0]
  const last = coords.value[coords.value.length - 1]
  return `${linePath.value} L${last.x.toFixed(2)} 100 L${first.x.toFixed(2)} 100 Z`
})
</script>

<template>
  <div class="trend-chart" :style="{ height: `${height}px` }">
    <template v-if="points.length">
      <div class="trend-plot">
        <svg class="trend-svg" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" :stop-color="color" stop-opacity="0.28" />
              <stop offset="100%" :stop-color="color" stop-opacity="0" />
            </linearGradient>
          </defs>
          <line v-for="line in 4" :key="line" x1="0" x2="100" :y1="line * 20" :y2="line * 20" class="trend-grid" />
          <path :d="areaPath" :fill="`url(#${gradientId})`" />
          <path
            :d="linePath"
            fill="none"
            :stroke="color"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
            vector-effect="non-scaling-stroke"
          />
        </svg>
        <span
          v-for="(coord, index) in coords"
          :key="index"
          class="trend-dot"
          :style="{ left: `${coord.x}%`, top: `${coord.y}%`, backgroundColor: color }"
          :title="`${points[index].label}: ${points[index].value}`"
        />
      </div>
      <div class="trend-labels">
        <span v-for="(point, index) in points" :key="index" class="trend-label">{{ point.label }}</span>
      </div>
    </template>
    <div v-else class="trend-empty">暂无趋势数据</div>
  </div>
</template>

<style scoped>
.trend-chart {
  display: flex;
  flex-direction: column;
  width: 100%;
  min-height: 160px;
}

.trend-plot {
  position: relative;
  flex: 1 1 auto;
  min-height: 0;
}

.trend-svg {
  display: block;
  width: 100%;
  height: 100%;
  overflow: visible;
}

.trend-grid {
  stroke: #eef2f7;
  stroke-width: 1;
  vector-effect: non-scaling-stroke;
}

.trend-dot {
  position: absolute;
  width: 9px;
  height: 9px;
  border: 2px solid #ffffff;
  border-radius: 999px;
  box-shadow: 0 4px 10px rgba(15, 23, 42, 0.16);
  transform: translate(-50%, -50%);
}

.trend-labels {
  display: flex;
  justify-content: space-between;
  gap: 4px;
  height: 26px;
  padding: 8px 2px 0;
}

.trend-label {
  flex: 1 1 0;
  overflow: hidden;
  color: #94a3b8;
  font-size: 11px;
  line-height: 1;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.trend-empty {
  display: flex;
  flex: 1 1 auto;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  font-size: 13px;
}
</style>
