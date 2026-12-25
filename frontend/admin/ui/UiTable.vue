<script setup>
import UiButton from './UiButton.vue';

defineEmits(['retry', 'row-click']);
defineProps({
  error: String,
  columns: { type: Array, required: true },
  rows: { type: Array, default: () => [] },
  rowKey: { type: [String, Function], default: 'id' },
  loading: Boolean,
  loadingText: { type: String, default: '加载中…' },
  emptyText: { type: String, default: '暂无数据' },
});
</script>

<template>
  <div
    class="ui-table ui-table-wrap"
    :class="{ wide: columns.length + ($slots.actions ? 1 : 0) >= 6 }"
  >
    <table :aria-busy="loading">
      <thead>
        <tr>
          <th
            v-for="col in columns"
            :key="col.key"
            scope="col"
            :style="{
              textAlign: col.align,
              width: typeof col.width === 'number' ? col.width + 'px' : col.width,
            }"
          >
            {{ col.label }}
          </th>
          <th v-if="$slots.actions" scope="col" class="ui-actions">操作</th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="loading || !rows.length">
          <td class="ui-message" :colspan="columns.length + ($slots.actions ? 1 : 0)">
            <div v-if="error && !loading" class="ui-failure" role="alert">
              {{ error }}
              <UiButton variant="secondary" size="sm" @click="$emit('retry')">重试</UiButton>
            </div>
            <template v-else>{{ loading ? loadingText : emptyText }}</template>
          </td>
        </tr>
        <template v-else>
          <tr
            v-for="(row, index) in rows"
            @click="$emit('row-click', row)"
            :key="typeof rowKey === 'function' ? rowKey(row) : row[rowKey]"
          >
            <td v-for="col in columns" :key="col.key" :style="{ textAlign: col.align }">
              <slot :name="'cell-' + col.key" :row="row" :value="row[col.key]" :index="index">{{
                row[col.key] ?? '—'
              }}</slot>
            </td>
            <td v-if="$slots.actions" class="ui-actions" @click.stop>
              <slot name="actions" :row="row" :index="index" />
            </td>
          </tr>
        </template>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
.ui-table {
  overflow-x: auto;
}
.ui-table table {
  border-collapse: separate;
  border-spacing: 0;
  width: 100%;
  text-align: left;
  margin: var(--space-0);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  font-variant-numeric: tabular-nums;
  color: var(--color-text);
  background: var(--color-surface);
}
.ui-table.wide table {
  min-width: var(--table-min-width, 800px);
}
.ui-table th,
.ui-table td {
  max-width: none;
  padding: var(--space-2) var(--space-3);
  height: var(--space-7);
  font: inherit;
  text-align: left;
  border-bottom: 1px solid var(--color-border);
  border-radius: 0;
  transition: none;
  overflow-wrap: anywhere;
}
.ui-table th {
  white-space: nowrap;
  height: var(--space-6);
  font-weight: var(--font-medium);
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
}
.ui-table tbody tr:hover {
  background: var(--color-surface-muted);
}
.ui-table .ui-actions {
  position: sticky;
  right: 0;
  z-index: 1;
  width: 1%;
  box-shadow: -1px 0 var(--color-border);
  background: var(--color-surface);
  text-align: right;
  white-space: nowrap;
}
.ui-table th.ui-actions,
.ui-table tr:hover td.ui-actions {
  background: var(--color-surface-muted);
}
.ui-failure {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-3);
  padding: var(--space-4);
  color: var(--color-danger-fg);
}
.ui-table .ui-message {
  text-align: center;
  color: var(--color-text-tertiary);
}
@media (max-width: 1160px) {
  .ui-table.wide th,
  .ui-table.wide td {
    padding-inline: var(--space-2);
  }
}
</style>
