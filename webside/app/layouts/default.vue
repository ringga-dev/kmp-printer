<script setup lang="ts">
const route = useRoute()
const mobileNavOpen = ref(false)

const navLinks = [
  { label: 'Overview', to: '/' },
  { label: 'Docs', to: '/docs/getting-started' },
  { label: 'Printers', to: '/docs/supported-printers' },
  { label: 'Examples', to: '/examples' },
  { label: 'UI Kit', to: '/docs/printer-ui' }
]
</script>

<template>
  <div class="min-h-screen flex flex-col">
    <!-- Sticky Header -->
    <header class="sticky top-0 z-50 border-b border-slate-200/80 dark:border-slate-800/80 bg-white/80 dark:bg-slate-950/80 backdrop-blur-xl">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-4">
        <NuxtLink to="/" class="shrink-0">
          <Logo />
        </NuxtLink>

        <nav class="hidden md:flex items-center gap-1">
          <NuxtLink
            v-for="link in navLinks"
            :key="link.to"
            :to="link.to"
            class="px-3.5 py-2 rounded-lg text-sm font-semibold transition-colors"
            :class="route.path === link.to || (link.to === '/docs/getting-started' && route.path.startsWith('/docs') && route.path !== '/docs/supported-printers' && route.path !== '/docs/printer-ui')
              ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
              : 'text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-900'"
          >
            {{ link.label }}
          </NuxtLink>
        </nav>

        <div class="flex items-center gap-2">
          <ColorModeButton />

          <a
            href="https://github.com/ringga-dev/kmp-printer"
            target="_blank"
            rel="noopener"
            aria-label="GitHub repository"
            class="hidden sm:inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold border border-slate-200 dark:border-slate-800 text-slate-700 dark:text-slate-200 hover:border-emerald-500/50 transition-colors"
          >
            <UIcon name="i-simple-icons-github" class="w-4 h-4" />
            <span>GitHub</span>
          </a>

          <UButton
            to="/docs/getting-started"
            color="primary"
            variant="solid"
            size="sm"
            class="hidden sm:inline-flex font-bold"
          >
            Get Started
          </UButton>

          <UButton
            icon="i-heroicons-bars-3"
            color="neutral"
            variant="ghost"
            class="md:hidden"
            aria-label="Open menu"
            @click="mobileNavOpen = true"
          />
        </div>
      </div>
    </header>

    <!-- Main Content -->
    <main class="flex-grow">
      <slot />
    </main>

    <!-- Structured Footer -->
    <footer class="border-t border-slate-200 dark:border-slate-800/80 bg-white/60 dark:bg-slate-950/60 mt-16">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 py-12">
        <div class="grid md:grid-cols-4 gap-10 pb-10 border-b border-slate-200/70 dark:border-slate-800/70">
          <div class="md:col-span-2 space-y-4">
            <Logo />
            <p class="text-sm text-slate-600 dark:text-slate-400 max-w-md leading-relaxed">
              Modular Kotlin Multiplatform thermal printing suite supporting ESC/POS, TSPL, CPCL, StarPRNT, and adaptive Compose Multiplatform UI across Android, iOS, JVM Desktop, JS, and WasmJS.
            </p>
            <div class="flex flex-wrap gap-2">
              <span class="px-2.5 py-1 rounded-md text-xs font-mono bg-slate-100 dark:bg-slate-900 text-slate-600 dark:text-slate-300 border border-slate-200 dark:border-slate-800">
                io.github.ringga-dev:kmp_printer:3.0.0
              </span>
              <span class="px-2.5 py-1 rounded-md text-xs font-mono bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border border-emerald-500/20">
                MIT License
              </span>
            </div>
          </div>

          <div class="space-y-3">
            <h4 class="text-xs font-bold uppercase tracking-widest text-slate-400">Documentation</h4>
            <ul class="space-y-2 text-sm text-slate-600 dark:text-slate-400">
              <li><NuxtLink to="/docs/getting-started" class="hover:text-emerald-600 dark:hover:text-emerald-400">Getting Started</NuxtLink></li>
              <li><NuxtLink to="/docs/printing" class="hover:text-emerald-600 dark:hover:text-emerald-400">Protocols &amp; Printing</NuxtLink></li>
              <li><NuxtLink to="/docs/supported-printers" class="hover:text-emerald-600 dark:hover:text-emerald-400">Supported Printers</NuxtLink></li>
              <li><NuxtLink to="/docs/api-migration" class="hover:text-emerald-600 dark:hover:text-emerald-400">v3.0 Migration Guide</NuxtLink></li>
              <li><NuxtLink to="/docs/printer-ui" class="hover:text-emerald-600 dark:hover:text-emerald-400">Compose UI Kit</NuxtLink></li>
            </ul>
          </div>

          <div class="space-y-3">
            <h4 class="text-xs font-bold uppercase tracking-widest text-slate-400">Ecosystem</h4>
            <ul class="space-y-2 text-sm text-slate-600 dark:text-slate-400">
              <li><a href="https://github.com/ringga-dev/kmp-printer" target="_blank" rel="noopener" class="hover:text-emerald-600 dark:hover:text-emerald-400">GitHub Repository</a></li>
              <li><a href="https://github.com/ringga-dev/kmp-printer/releases" target="_blank" rel="noopener" class="hover:text-emerald-600 dark:hover:text-emerald-400">Releases &amp; Binaries</a></li>
              <li><a href="https://central.sonatype.com/namespace/io.github.ringga-dev" target="_blank" rel="noopener" class="hover:text-emerald-600 dark:hover:text-emerald-400">Maven Central Portal</a></li>
              <li><NuxtLink to="/examples" class="hover:text-emerald-600 dark:hover:text-emerald-400">Interactive Examples</NuxtLink></li>
              <li><a href="https://trakteer.id/ringga_dev/gift" target="_blank" rel="noopener" class="hover:text-emerald-600 dark:hover:text-emerald-400">Support via Trakteer</a></li>
            </ul>
          </div>
        </div>

        <div class="pt-6 flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-slate-500">
          <span>&copy; {{ new Date().getFullYear() }} Ringga — KmpPrinter Multiplatform Library</span>
          <span>Built with Kotlin Multiplatform &amp; Compose Multiplatform</span>
        </div>
      </div>
    </footer>

    <!-- Mobile Nav Drawer -->
    <USlideover v-model:open="mobileNavOpen" side="right">
      <template #content>
        <div class="p-6 space-y-6">
          <div class="flex items-center justify-between">
            <Logo />
            <UButton icon="i-heroicons-x-mark" color="neutral" variant="ghost" @click="mobileNavOpen = false" />
          </div>
          <nav class="space-y-1">
            <NuxtLink
              v-for="link in navLinks"
              :key="link.to"
              :to="link.to"
              class="block px-4 py-3 rounded-xl text-sm font-semibold transition-colors"
              :class="route.path === link.to
                ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                : 'text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-900'"
              @click="mobileNavOpen = false"
            >
              {{ link.label }}
            </NuxtLink>
          </nav>
          <a
            href="https://github.com/ringga-dev/kmp-printer"
            target="_blank"
            rel="noopener"
            class="flex items-center justify-center gap-2 w-full py-2.5 rounded-xl border border-slate-200 dark:border-slate-800 text-sm font-semibold"
          >
            <UIcon name="i-simple-icons-github" class="w-4 h-4" />
            <span>View on GitHub</span>
          </a>
        </div>
      </template>
    </USlideover>
  </div>
</template>
