<script setup lang="ts">
defineProps<{
  name: string
  detail?: string
  icon: string
}>()
</script>

<template>
  <div class="group flex flex-col items-center gap-2.5 p-5 rounded-2xl bg-white dark:bg-slate-900/70 border border-slate-200 dark:border-slate-800 hover:border-emerald-500/60 dark:hover:border-emerald-500/50 transition-all shadow-xs hover:shadow-md">
    <div class="w-12 h-12 rounded-xl bg-slate-100 dark:bg-slate-800 flex items-center justify-center group-hover:bg-emerald-500/15 transition-colors">
      <UIcon :name="icon" class="w-6 h-6 text-slate-600 dark:text-slate-300 group-hover:text-emerald-600 dark:group-hover:text-emerald-400 transition-colors" />
    </div>
    <span class="text-sm font-bold text-slate-900 dark:text-white">{{ name }}</span>
    <span v-if="detail" class="text-[11px] font-mono text-slate-500 dark:text-slate-400 text-center">{{ detail }}</span>
  </div>
</template>
