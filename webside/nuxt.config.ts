// https://nuxt.com/docs/api/configuration/nuxt-config
export default defineNuxtConfig({
  compatibilityDate: '2026-05-08',
  future: {
    compatibilityVersion: 4
  },
  devtools: { enabled: true },

  modules: [
    '@nuxt/content',
    '@nuxt/image',
    '@nuxt/scripts',
    '@nuxt/ui'
  ],

  app: {
    baseURL: process.env.NUXT_APP_BASE_URL || '/',
    head: {
      htmlAttrs: {
        lang: 'en'
      },
      title: 'KmpPrinter v3.0 — Modular Kotlin Multiplatform Thermal Printing Suite',
      meta: [
        {
          name: 'description',
          content: 'Modular Kotlin Multiplatform thermal printing library for ESC/POS, TSPL, CPCL, StarPRNT, and Compose Multiplatform UI across Android, iOS, JVM Desktop, JS, and WasmJS.'
        },
        {
          property: 'og:title',
          content: 'KmpPrinter v3.0 — Kotlin Multiplatform Thermal Printing Suite'
        },
        {
          property: 'og:description',
          content: 'ESC/POS receipts, TSPL labels, CPCL courier waybills, StarPRNT POS, and Compose UI across Android, iOS, Desktop & Web.'
        },
        {
          property: 'og:url',
          content: 'https://ringga-dev.github.io/kmp-printer/'
        }
      ]
    }
  },

  content: {
    build: {
      markdown: {
        highlight: {
          theme: {
            default: 'github-dark',
            dark: 'github-dark'
          },
          langs: ['kotlin', 'bash', 'xml', 'yaml', 'json']
        }
      }
    }
  },

  css: ['~/assets/css/main.css']
})
