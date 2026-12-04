<script setup lang="ts">
const route = useRoute()

const { data: page } = await useAsyncData(`doc:${route.path}`, () => {
  return queryCollection('docs').path(route.path).first()
})

if (!page.value) {
  throw createError({ statusCode: 404, statusMessage: 'Documentation page not found' })
}

const { data: allDocs } = await useAsyncData('docs-sidebar', () => {
  return queryCollection('docs').all()
})

const orderedDocs = computed(() => {
  const list = [...(allDocs.value || [])]
  return list.sort((a: any, b: any) => {
    const orderA = typeof a.order === 'number' ? a.order : 999
    const orderB = typeof b.order === 'number' ? b.order : 999
    if (orderA !== orderB) return orderA - orderB
    return String(a.title).localeCompare(String(b.title))
  })
})

const groupedNav = computed(() => {
  const groups = new Map<string, any[]>()
  for (const item of orderedDocs.value) {
    const groupName = (item as any).category || 'Documentation'
    if (!groups.has(groupName)) groups.set(groupName, [])
    groups.get(groupName)!.push(item)
  }
  return Array.from(groups.entries()).map(([category, items]) => ({ category, items }))
})

const tocLinks = computed(() => {
  return (page.value as any)?.body?.toc?.links || []
})

const isSidebarOpen = ref(false)
</script>

<template>
  <div class="max-w-7xl mx-auto px-4 sm:px-6 py-10">
    <!-- Mobile Doc Menu Trigger -->
    <div class="lg:hidden flex items-center justify-between mb-6 pb-4 border-b border-slate-200 dark:border-slate-800">
      <UButton
        icon="i-heroicons-bars-3-bottom-left"
        variant="outline"
        color="neutral"
        size="sm"
        @click="isSidebarOpen = true"
      >
        Documentation Menu
      </UButton>
      <span class="text-xs font-mono text-slate-500 truncate max-w-[55%]">{{ page?.title }}</span>
    </div>

    <div class="grid lg:grid-cols-12 gap-10">
      <!-- Left Sticky Sidebar -->
      <aside class="hidden lg:block lg:col-span-3">
        <nav class="sticky top-24 space-y-6 max-h-[calc(100vh-120px)] overflow-y-auto pr-2">
          <div v-for="group in groupedNav" :key="group.category" class="space-y-2">
            <h4 class="text-[11px] font-bold uppercase tracking-widest text-slate-400 px-3">
              {{ group.category }}
            </h4>
            <ul class="space-y-1">
              <li v-for="item in group.items" :key="item.path">
                <NuxtLink
                  :to="item.path"
                  class="block px-3 py-2 rounded-lg text-sm transition-colors"
                  :class="route.path === item.path
                    ? 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-300 font-bold border-l-2 border-emerald-500 rounded-l-none'
                    : 'text-slate-600 dark:text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-900 hover:text-slate-900 dark:hover:text-white'"
                >
                  {{ item.title }}
                </NuxtLink>
              </li>
            </ul>
          </div>
        </nav>
      </aside>

      <!-- Main Markdown Article -->
      <article class="lg:col-span-7 min-w-0">
        <div v-if="page" class="prose prose-slate dark:prose-invert max-w-none">
          <header class="mb-8 pb-8 border-b border-slate-200 dark:border-slate-800">
            <div class="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-emerald-600 dark:text-emerald-400 mb-3">
              <span>{{ (page as any).category || 'Documentation' }}</span>
              <UIcon name="i-heroicons-chevron-right" class="w-3.5 h-3.5" />
              <span class="text-slate-500 dark:text-slate-400">{{ page.title }}</span>
            </div>
            <h1 class="text-3xl sm:text-5xl font-black tracking-tight text-slate-950 dark:text-white mb-3 font-display">
              {{ page.title }}
            </h1>
            <p class="text-lg text-slate-600 dark:text-slate-400 m-0!">
              {{ page.description }}
            </p>
          </header>

          <ContentRenderer :value="page" />

          <!-- Bottom Prev / Next Cards -->
          <div class="mt-14 pt-8 border-t border-slate-200 dark:border-slate-800 grid sm:grid-cols-2 gap-4 not-prose">
            <NuxtLink
              v-if="page.prev"
              :to="page.prev"
              class="p-4 rounded-xl border border-slate-200 dark:border-slate-800 hover:border-emerald-500/60 transition-colors flex items-center gap-3 bg-white dark:bg-slate-900/60"
            >
              <UIcon name="i-heroicons-arrow-left" class="w-4 h-4 text-slate-400" />
              <div>
                <div class="text-[11px] font-bold uppercase tracking-wider text-slate-400">Previous</div>
                <div class="text-sm font-bold text-slate-900 dark:text-white">{{ page.prev.replace('/docs/', '') }}</div>
              </div>
            </NuxtLink>
            <div v-else />

            <NuxtLink
              v-if="page.next"
              :to="page.next"
              class="p-4 rounded-xl border border-slate-200 dark:border-slate-800 hover:border-emerald-500/60 transition-colors flex items-center justify-end gap-3 text-right bg-white dark:bg-slate-900/60"
            >
              <div>
                <div class="text-[11px] font-bold uppercase tracking-wider text-emerald-600 dark:text-emerald-400">Next</div>
                <div class="text-sm font-bold text-slate-900 dark:text-white">{{ page.next.replace('/docs/', '') }}</div>
              </div>
              <UIcon name="i-heroicons-arrow-right" class="w-4 h-4 text-emerald-500" />
            </NuxtLink>
          </div>
        </div>
      </article>

      <!-- Right Table of Contents -->
      <aside class="hidden xl:block xl:col-span-2">
        <div v-if="tocLinks.length" class="sticky top-24 space-y-3">
          <h4 class="text-[11px] font-bold uppercase tracking-widest text-slate-400">
            On This Page
          </h4>
          <ul class="space-y-2 text-xs border-l border-slate-200 dark:border-slate-800 pl-3">
            <li v-for="link in tocLinks" :key="link.id">
              <a
                :href="`#${link.id}`"
                class="text-slate-600 dark:text-slate-400 hover:text-emerald-600 dark:hover:text-emerald-400 transition-colors block"
              >
                {{ link.text }}
              </a>
            </li>
          </ul>
        </div>
      </aside>
    </div>

    <!-- Mobile Sidebar Drawer -->
    <USlideover v-model:open="isSidebarOpen" side="left">
      <template #content>
        <div class="p-6 space-y-6 overflow-y-auto h-full">
          <div class="flex items-center justify-between">
            <Logo />
            <UButton icon="i-heroicons-x-mark" color="neutral" variant="ghost" @click="isSidebarOpen = false" />
          </div>
          <nav class="space-y-5">
            <div v-for="group in groupedNav" :key="group.category" class="space-y-1.5">
              <h4 class="text-[11px] font-bold uppercase tracking-widest text-slate-400 px-3">
                {{ group.category }}
              </h4>
              <ul class="space-y-1">
                <li v-for="item in group.items" :key="item.path">
                  <NuxtLink
                    :to="item.path"
                    class="block px-3 py-2 rounded-lg text-sm"
                    :class="route.path === item.path
                      ? 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-300 font-bold'
                      : 'text-slate-600 dark:text-slate-400'"
                    @click="isSidebarOpen = false"
                  >
                    {{ item.title }}
                  </NuxtLink>
                </li>
              </ul>
            </div>
          </nav>
        </div>
      </template>
    </USlideover>
  </div>
</template>
