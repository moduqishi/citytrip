<template>
  <section class="sort-shell">
    <div class="sort-intro">
      <p class="sort-kicker">BROWSE ORDER</p>
    </div>

    <div class="sort-block">
      <span class="sort-label">排序</span>
      <div class="sort-row">
        <button
          v-for="item in sortOptions"
          :key="item.value"
          type="button"
          class="sort-pill"
          :class="{ active: modelSort === item.value }"
          @click="$emit('update:sort', item.value); $emit('change')"
        >
          {{ item.label }}
        </button>
      </div>
    </div>
  </section>
</template>

<script setup>
defineProps({
  modelSort: {
    type: String,
    default: 'latest'
  }
})

defineEmits(['update:sort', 'change'])

const sortOptions = [
  { label: '最新优先', value: 'latest' },
  { label: '热度优先', value: 'hot' }
]
</script>

<style scoped>
.sort-shell {
  display: grid;
  gap: 20px;
  margin-top: 0;
  padding: 24px 26px;
  border-radius: var(--radius-panel);
  border: 1px solid rgba(188, 214, 255, 0.84);
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.94), rgba(246, 250, 255, 0.9));
  box-shadow: var(--shadow-soft);
}

.sort-intro,
.sort-block {
  display: grid;
}

.sort-intro {
  gap: 8px;
}

.sort-block {
  gap: 12px;
}

.sort-kicker {
  margin: 0;
  color: var(--brand-600);
  letter-spacing: 0.18em;
  font-size: 12px;
}

.sort-label {
  color: var(--text-soft);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.sort-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.sort-pill {
  min-height: 40px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid rgba(188, 214, 255, 0.84);
  background: rgba(246, 250, 255, 0.96);
  color: var(--text-body);
  cursor: pointer;
  transition: all 0.2s ease;
}

.sort-pill.active {
  border-color: transparent;
  background: linear-gradient(135deg, var(--brand-500), #81bbff);
  color: #fff;
  box-shadow: 0 10px 24px rgba(95, 158, 255, 0.18);
}
</style>
