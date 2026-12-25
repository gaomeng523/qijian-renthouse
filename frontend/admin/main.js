import { createApp } from 'vue'
import App from './App.vue'
import './style.css'
import './tokens.css'

if (location.hash === '#ui-preview') {
  import('./ui/Preview.vue').then(({ default: Preview }) => createApp(Preview).mount('#app'))
} else {
  createApp(App).mount('#app')
}
