<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ApiCallError } from '@/types/api'

const router = useRouter()
const auth = useAuthStore()

const email = ref('admin@arca.local')
const password = ref('password1!')
const loading = ref(false)
const error = ref<string | null>(null)

async function onSubmit() {
  error.value = null
  loading.value = true
  try {
    await auth.login(email.value, password.value)
    await router.push({ name: 'dashboard' })
  } catch (e) {
    if (e instanceof ApiCallError) {
      error.value = `${e.message} (${e.code})`
    } else {
      error.value = '로그인에 실패했습니다.'
    }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="wrap">
    <div class="card login-card stack-lg">
      <div class="brand">
        <h1>Arca</h1>
        <p class="muted">금융회계 도메인 포트폴리오</p>
      </div>

      <form class="stack" @submit.prevent="onSubmit">
        <div class="stack-sm">
          <label for="email">이메일</label>
          <input
            id="email"
            v-model="email"
            type="email"
            autocomplete="username"
            required
          />
        </div>

        <div class="stack-sm">
          <label for="password">비밀번호</label>
          <input
            id="password"
            v-model="password"
            type="password"
            autocomplete="current-password"
            required
          />
        </div>

        <div v-if="error" class="error">{{ error }}</div>

        <button class="primary" type="submit" :disabled="loading">
          {{ loading ? '로그인 중…' : '로그인' }}
        </button>

        <p class="muted seed">
          V2 시드 계정: <code>admin@arca.local</code> / <code>password1!</code>
        </p>
      </form>
    </div>
  </div>
</template>

<style scoped>
.wrap {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #11263b, #2b6fb5);
}

.login-card {
  width: 360px;
  padding: 32px;
}

.brand h1 {
  margin: 0;
  font-size: 32px;
  letter-spacing: 0.5px;
}
.brand p { margin: 4px 0 0; }

label {
  display: block;
  font-size: 12px;
  color: var(--color-text-muted);
  margin-bottom: 4px;
}

.error {
  color: var(--color-danger);
  background: #fde8e6;
  padding: 8px 10px;
  border-radius: var(--radius);
  font-size: 13px;
}

.seed {
  font-size: 12px;
  text-align: center;
}
.seed code {
  background: #f0f2f5;
  padding: 1px 4px;
  border-radius: 3px;
  font-family: var(--font-mono);
}
</style>
