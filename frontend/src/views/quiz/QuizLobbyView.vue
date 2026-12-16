<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Check,
  Copy,
  Eye,
  EyeOff,
  Play,
  QrCode,
  Shield,
  Sliders,
  UserPlus,
  Users,
  Volume2,
  X,
} from 'lucide-vue-next'
import QuizBrandLogo from '../../components/quiz/QuizBrandLogo.vue'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

const route = useRoute()
const router = useRouter()
const quizStore = useQuizStore()

const hidePin = ref(false)
const showQr = ref(false)
const copied = ref(false)
const joinModalOpen = ref(false)
const activeSettingsTab = ref<'sound' | 'gameplay' | 'safety'>('sound')

const nickname = ref(quizStore.currentPlayerName)
const selectedEmoji = ref(quizStore.currentPlayerEmoji)
const selectedBg = ref(quizStore.currentPlayerBg)

const avatarEmojis = ['🚀', '🦊', '🐼', '🦄', '🐱', '🐸', '🦁', '🐙', '🤖', '🦉']
const avatarColors = ['#6FEEFF', '#C6EA84', '#FFC679', '#FF94AB', '#ABFDD7', '#FFA7A0']

// Local lobby settings (matching quiz.com lobby toggles)
const musicVolume = ref(65)
const effectsVolume = ref(80)
const teamMode = ref(false)
const hideLeaderboard = ref(false)
const safeNamesOnly = ref(true)
const hideWrongTypeAnswers = ref(false)

const quiz = computed(() => quizStore.getQuizById(String(route.params.quizId ?? '')) ?? null)

onMounted(() => {
  quizStore.resetLobby()
})

async function copyPin() {
  if (!quiz.value) return
  try {
    await navigator.clipboard.writeText(quiz.value.pin)
  } catch {
    // ignore clipboard restrictions
  }
  copied.value = true
  window.setTimeout(() => {
    copied.value = false
  }, 1800)
}

function savePlayerJoin() {
  quizStore.joinLobbyOnThisDevice(nickname.value, selectedEmoji.value, selectedBg.value)
  joinModalOpen.value = false
}

function addDemoBot() {
  const randomNames = ['Gia Huy', 'Khánh Ngọc', 'Đức Anh', 'Phương Linh', 'Hoàng Sơn', 'Thảo Nhi']
  const name = randomNames[quizStore.lobbyPlayers.length % randomNames.length] ?? 'Học viên mới'
  const emoji = avatarEmojis[quizStore.lobbyPlayers.length % avatarEmojis.length] ?? '🚀'
  const bg = avatarColors[quizStore.lobbyPlayers.length % avatarColors.length] ?? '#6FEEFF'
  quizStore.lobbyPlayers.push({
    id: `guest-${Date.now()}`,
    name,
    avatarEmoji: emoji,
    avatarBg: bg,
    isHost: false,
    isCurrentUser: false,
    score: 0,
  })
}

function startGame() {
  if (!quiz.value) return
  void router.push({ name: 'quiz-play', params: { quizId: quiz.value.id } })
}
</script>

<template>
  <div class="quiz-app quiz-dark-bg lobby-page q-pattern-bg">
    <header class="lobby-topbar">
      <div class="lobby-top-left">
        <RouterLink v-if="quiz" :to="`/quiz/${quiz.id}`" class="lobby-back">
          <ArrowLeft :size="16" />
          <span>Chi tiết</span>
        </RouterLink>
        <span v-if="quiz" class="lobby-pin-mini">
          PIN {{ hidePin ? '••• •••' : quiz.pin }}
        </span>
      </div>

      <div class="lobby-top-right">
        <span class="player-count-badge">
          <Users :size="15" />
          <span>{{ quizStore.lobbyPlayers.length }} / 300 người chơi</span>
        </span>
      </div>
    </header>

    <main v-if="quiz" class="lobby-main">
      <div class="lobby-hero">
        <QuizBrandLogo />
        <p class="lobby-join-hint">Mở <strong>CourseHub Quiz</strong> và nhập mã PIN bên dưới:</p>

        <div class="lobby-pin-display">
          <span class="pin-digits">{{ hidePin ? '••• •••' : quiz.pin }}</span>
          <div class="pin-controls">
            <button type="button" class="pin-ctrl-btn" @click="copyPin">
              <Check v-if="copied" :size="15" />
              <Copy v-else :size="15" />
              <span>{{ copied ? 'Đã sao chép' : 'Sao chép' }}</span>
            </button>
            <button type="button" class="pin-ctrl-btn" @click="hidePin = !hidePin">
              <EyeOff v-if="hidePin" :size="15" />
              <Eye v-else :size="15" />
              <span>{{ hidePin ? 'Hiện PIN' : 'Ẩn PIN' }}</span>
            </button>
            <button type="button" class="pin-ctrl-btn" @click="showQr = !showQr">
              <QrCode :size="15" />
              <span>Mã QR</span>
            </button>
          </div>
        </div>

        <div v-if="showQr" class="qr-card" aria-label="Mã QR tham gia phòng (mô phỏng)">
          <svg viewBox="0 0 120 120" width="120" height="120">
            <rect width="120" height="120" rx="8" fill="#ffffff" />
            <rect x="12" y="12" width="28" height="28" fill="#0b1618" />
            <rect x="17" y="17" width="18" height="18" fill="#ffffff" />
            <rect x="21" y="21" width="10" height="10" fill="#0b1618" />
            <rect x="80" y="12" width="28" height="28" fill="#0b1618" />
            <rect x="85" y="17" width="18" height="18" fill="#ffffff" />
            <rect x="89" y="21" width="10" height="10" fill="#0b1618" />
            <rect x="12" y="80" width="28" height="28" fill="#0b1618" />
            <rect x="17" y="85" width="18" height="18" fill="#ffffff" />
            <rect x="21" y="89" width="10" height="10" fill="#0b1618" />
            <rect x="50" y="20" width="10" height="10" fill="#0b1618" />
            <rect x="50" y="42" width="20" height="10" fill="#0b1618" />
            <rect x="60" y="60" width="14" height="14" fill="#0b1618" />
            <rect x="82" y="54" width="12" height="12" fill="#0b1618" />
            <rect x="52" y="84" width="12" height="20" fill="#0b1618" />
            <rect x="74" y="84" width="28" height="12" fill="#0b1618" />
          </svg>
          <span>Quét để tham gia phòng · PIN {{ quiz.pin }}</span>
        </div>

        <div class="lobby-main-ctas">
          <button type="button" class="q-btn-3d q-btn-cream" @click="joinModalOpen = true">
            <UserPlus :size="17" />
            <span>Tùy chỉnh tên & Avatar</span>
          </button>

          <button type="button" class="q-btn-3d q-btn-emerald lobby-start-btn" @click="startGame">
            <Play :size="18" fill="currentColor" />
            <span>Bắt đầu trò chơi</span>
          </button>
        </div>
      </div>

      <!-- Player Roster -->
      <section class="roster-card">
        <div class="roster-head">
          <h2>Người chơi trong phòng ({{ quizStore.lobbyPlayers.length }})</h2>
          <button type="button" class="add-bot-btn" @click="addDemoBot">
            + Thêm học viên mô phỏng
          </button>
        </div>

        <div class="player-chips">
          <div
            v-for="player in quizStore.lobbyPlayers"
            :key="player.id"
            class="player-pill"
            :class="{ me: player.isCurrentUser }"
          >
            <span class="p-avatar" :style="{ backgroundColor: player.avatarBg }">
              {{ player.avatarEmoji }}
            </span>
            <span class="p-name">{{ player.name }}</span>
            <span v-if="player.isHost" class="p-tag host">HOST</span>
            <span v-else-if="player.isCurrentUser" class="p-tag me">BẠN</span>
          </div>
        </div>
      </section>

      <!-- Lobby Summary & Settings Tabs matching quiz.com -->
      <section class="lobby-bottom-grid">
        <div class="lobby-quiz-card">
          <img :src="quiz.settings.coverImage" :alt="quiz.settings.title" />
          <div>
            <h3>{{ quiz.settings.title }}</h3>
            <p>{{ quiz.slides.length }} slide · Tác giả: {{ quiz.authorName }}</p>
            <button
              type="button"
              class="q-editor-btn q-editor-btn-preview mt-2"
              @click="router.push({ name: 'quiz-play', params: { quizId: quiz.id }, query: { preview: '1' } })"
            >
              Xem trước câu hỏi
            </button>
          </div>
        </div>

        <div class="lobby-settings-card">
          <div class="settings-tabs">
            <button
              type="button"
              :class="{ active: activeSettingsTab === 'sound' }"
              @click="activeSettingsTab = 'sound'"
            >
              <Volume2 :size="15" /> Âm thanh
            </button>
            <button
              type="button"
              :class="{ active: activeSettingsTab === 'gameplay' }"
              @click="activeSettingsTab = 'gameplay'"
            >
              <Sliders :size="15" /> Luật chơi
            </button>
            <button
              type="button"
              :class="{ active: activeSettingsTab === 'safety' }"
              @click="activeSettingsTab = 'safety'"
            >
              <Shield :size="15" /> An toàn
            </button>
          </div>

          <div v-if="activeSettingsTab === 'sound'" class="settings-panel">
            <label class="slider-row">
              <span>Nhạc nền phòng chờ ({{ musicVolume }}%)</span>
              <input v-model.number="musicVolume" type="range" min="0" max="100" />
            </label>
            <label class="slider-row">
              <span>Hiệu ứng trả lời ({{ effectsVolume }}%)</span>
              <input v-model.number="effectsVolume" type="range" min="0" max="100" />
            </label>
          </div>

          <div v-else-if="activeSettingsTab === 'gameplay'" class="settings-panel">
            <label class="check-row">
              <input v-model="teamMode" type="checkbox" />
              <span>Chế độ đấu đội (Team mode)</span>
            </label>
            <label class="check-row">
              <input v-model="hideLeaderboard" type="checkbox" />
              <span>Ẩn bảng xếp hạng giữa các câu hỏi</span>
            </label>
          </div>

          <div v-else class="settings-panel">
            <label class="check-row">
              <input v-model="safeNamesOnly" type="checkbox" />
              <span>Chỉ cho phép tên hiển thị an toàn</span>
            </label>
            <label class="check-row">
              <input v-model="hideWrongTypeAnswers" type="checkbox" />
              <span>Ẩn câu trả lời sai ở dạng Nhập đáp án</span>
            </label>
          </div>
        </div>
      </section>
    </main>

    <!-- Avatar & Nickname Modal matching quiz.com -->
    <Teleport to="body">
      <div v-if="joinModalOpen" class="q-modal-backdrop" @click.self="joinModalOpen = false">
        <div class="q-modal-card avatar-modal" role="dialog" aria-modal="true" aria-label="Tùy chỉnh người chơi">
          <header class="avatar-head">
            <h3>Tùy chỉnh tên & Avatar</h3>
            <button type="button" class="close-x" @click="joinModalOpen = false"><X :size="18" /></button>
          </header>

          <div class="avatar-preview-wrap">
            <div class="avatar-big" :style="{ backgroundColor: selectedBg }">
              {{ selectedEmoji }}
            </div>
          </div>

          <label class="avatar-label">
            <span>Tên hiển thị của bạn</span>
            <input v-model="nickname" type="text" maxlength="24" placeholder="Nhập biệt danh..." />
          </label>

          <div class="picker-row">
            <span>Chọn biểu tượng:</span>
            <div class="emoji-grid">
              <button
                v-for="e in avatarEmojis"
                :key="e"
                type="button"
                class="emoji-btn"
                :class="{ active: selectedEmoji === e }"
                @click="selectedEmoji = e"
              >
                {{ e }}
              </button>
            </div>
          </div>

          <div class="picker-row">
            <span>Màu nền avatar:</span>
            <div class="color-grid">
              <button
                v-for="c in avatarColors"
                :key="c"
                type="button"
                class="color-dot"
                :style="{ backgroundColor: c }"
                :class="{ active: selectedBg === c }"
                @click="selectedBg = c"
              />
            </div>
          </div>

          <div class="avatar-footer">
            <button type="button" class="q-btn-3d q-btn-emerald" @click="savePlayerJoin">
              Xác nhận tham gia
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.lobby-page {
  display: flex;
  flex-direction: column;
  padding-bottom: 56px;
}

.lobby-topbar {
  height: 58px;
  padding: 0 20px;
  background: #133338;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.lobby-top-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.lobby-back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.09);
  color: #e4f3f5;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
}

.lobby-pin-mini {
  font-size: 15px;
  font-weight: 900;
  color: #c6ea84;
  letter-spacing: 0.06em;
}

.player-count-badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 13px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  color: #fffae6;
  font-size: 13px;
  font-weight: 800;
}

.lobby-main {
  width: min(100%, 980px);
  margin: 0 auto;
  padding: 36px 20px 0;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.lobby-hero {
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.lobby-join-hint {
  margin: 4px 0 0;
  font-size: 16px;
  color: #cfe8ec;
}

.lobby-pin-display {
  padding: 20px 32px;
  border-radius: 24px;
  background: #133338;
  border: 3px solid #0b1618;
  box-shadow: 0 8px 0 rgba(0, 0, 0, 0.3);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.pin-digits {
  font-size: clamp(44px, 8vw, 72px);
  font-weight: 900;
  line-height: 1;
  letter-spacing: 0.08em;
  color: #c6ea84;
  -webkit-text-stroke: 2.5px #0b1618;
  paint-order: stroke fill;
  text-shadow: 0 4px 0 #0b1618;
}

.pin-controls {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}

.pin-ctrl-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 13px;
  border: 0;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  color: #fffae6;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
}

.pin-ctrl-btn:hover {
  background: rgba(255, 255, 255, 0.18);
}

.qr-card {
  padding: 14px 18px;
  border-radius: 16px;
  background: #fffae6;
  color: #0b1618;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 900;
}

.lobby-main-ctas {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 14px;
}

.lobby-start-btn {
  padding: 12px 34px;
  font-size: 17px;
}

.roster-card {
  padding: 20px 22px;
  border-radius: 18px;
  background: rgba(19, 51, 56, 0.85);
  border: 1.5px solid rgba(255, 255, 255, 0.09);
}

.roster-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.roster-head h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 900;
}

.add-bot-btn {
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid rgba(111, 238, 255, 0.4);
  background: rgba(111, 238, 255, 0.1);
  color: #9bf3ff;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.player-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.player-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px 6px 7px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.1);
  border: 2px solid transparent;
  font-size: 14px;
  font-weight: 800;
}

.player-pill.me {
  border-color: #6feeff;
  background: rgba(111, 238, 255, 0.16);
}

.p-avatar {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 2px solid #0b1618;
  display: grid;
  place-items: center;
  font-size: 17px;
}

.p-tag {
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 900;
}

.p-tag.host {
  background: #ffc679;
  color: #0b1618;
}

.p-tag.me {
  background: #c6ea84;
  color: #0b1618;
}

.lobby-bottom-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.lobby-quiz-card,
.lobby-settings-card {
  padding: 18px;
  border-radius: 16px;
  background: rgba(19, 51, 56, 0.85);
  border: 1.5px solid rgba(255, 255, 255, 0.08);
}

.lobby-quiz-card {
  display: flex;
  gap: 14px;
  align-items: center;
}

.lobby-quiz-card img {
  width: 118px;
  aspect-ratio: 16 / 10;
  border-radius: 10px;
  object-fit: cover;
}

.lobby-quiz-card h3 {
  margin: 0 0 4px;
  font-size: 16px;
  font-weight: 900;
}

.lobby-quiz-card p {
  margin: 0;
  font-size: 13px;
  color: #a4c9ce;
}

.settings-tabs {
  display: flex;
  gap: 6px;
  margin-bottom: 14px;
}

.settings-tabs button {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 8px 10px;
  border: 0;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.07);
  color: #b7d7dc;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
}

.settings-tabs button.active {
  background: #00afc6;
  color: #ffffff;
}

.settings-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.slider-row,
.check-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 13px;
  font-weight: 700;
  color: #e4f3f5;
}

.check-row {
  justify-content: flex-start;
  cursor: pointer;
}

/* Avatar Modal */
.avatar-modal {
  padding: 20px 22px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.avatar-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.avatar-head h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 900;
}

.close-x {
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.1);
  color: #ffffff;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.avatar-preview-wrap {
  display: flex;
  justify-content: center;
}

.avatar-big {
  width: 84px;
  height: 84px;
  border-radius: 999px;
  border: 4px solid #0b1618;
  display: grid;
  place-items: center;
  font-size: 42px;
  box-shadow: 0 5px 0 #0b1618;
}

.avatar-label {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  font-weight: 800;
  color: #a9cfd4;
}

.avatar-label input {
  padding: 11px 14px;
  border-radius: 10px;
  border: 2px solid #0b1618;
  background: #fffae6;
  color: #0b1618;
  font-size: 15px;
  font-weight: 800;
}

.picker-row {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
  font-weight: 800;
  color: #a9cfd4;
}

.emoji-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.emoji-btn {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  border: 2px solid transparent;
  background: rgba(255, 255, 255, 0.08);
  font-size: 20px;
  cursor: pointer;
}

.emoji-btn.active {
  border-color: #6feeff;
  background: rgba(111, 238, 255, 0.2);
}

.color-grid {
  display: flex;
  gap: 10px;
}

.color-dot {
  width: 34px;
  height: 34px;
  border-radius: 999px;
  border: 3px solid #0b1618;
  cursor: pointer;
}

.color-dot.active {
  box-shadow: 0 0 0 3px #ffffff;
}

.avatar-footer {
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 760px) {
  .lobby-bottom-grid {
    grid-template-columns: 1fr;
  }
}
</style>
