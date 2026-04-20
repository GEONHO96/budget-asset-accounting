<script setup lang="ts">
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()

function onLogout() {
  auth.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <div class="layout">
    <aside class="sidebar">
      <div class="brand">
        <strong>Arca</strong>
        <small class="muted">회계자금 포트폴리오</small>
      </div>
      <nav>
        <RouterLink to="/dashboard">대시보드</RouterLink>
        <RouterLink to="/budgets">예산</RouterLink>
        <RouterLink to="/expenditures">지출결의</RouterLink>
        <RouterLink to="/trial-balances">시산표</RouterLink>
      </nav>
    </aside>
    <div class="main">
      <header class="topbar">
        <div class="user" v-if="auth.user">
          <span class="muted">{{ auth.user.role }}</span>
          <strong>{{ auth.user.name }}</strong>
          <span class="muted">({{ auth.user.email }})</span>
        </div>
        <button @click="onLogout">로그아웃</button>
      </header>
      <main class="content">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.layout {
  display: grid;
  grid-template-columns: 220px 1fr;
  min-height: 100vh;
}

.sidebar {
  background: #11263b;
  color: #e4e6ea;
  padding: 20px 16px;
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.brand {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.brand strong { font-size: 24px; letter-spacing: 0.5px; }
.brand .muted { color: #8a94a8; font-size: 12px; }

nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
nav a {
  padding: 8px 12px;
  border-radius: 6px;
  color: #d5d8de;
  font-size: 14px;
}
nav a:hover {
  background: #1c3450;
  text-decoration: none;
}
nav a.router-link-active {
  background: #2b6fb5;
  color: white;
  font-weight: 500;
}

.main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 16px;
  padding: 12px 24px;
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
}
.user {
  display: flex;
  gap: 8px;
  align-items: baseline;
}

.content {
  padding: 28px 32px;
  overflow-y: auto;
}
</style>
