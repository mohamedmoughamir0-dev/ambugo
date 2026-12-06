import axios from 'axios'
import { User } from 'oidc-client-ts'
import { CLIENT_ID, KEYCLOAK_URL } from './auth/oidcConfig.js'

const api = axios.create({ baseURL: '/api' })

// Ajoute le token Keycloak à chaque requête vers la gateway
api.interceptors.request.use((config) => {
  const stocke = sessionStorage.getItem(`oidc.user:${KEYCLOAK_URL}:${CLIENT_ID}`)
  if (stocke) {
    const user = User.fromStorageString(stocke)
    if (user?.access_token) config.headers.Authorization = `Bearer ${user.access_token}`
  }
  return config
})

/** Message d'erreur renvoyé par le backend ({ message }). */
export function messageErreur(err) {
  return err.response?.data?.message || 'Impossible de joindre le serveur'
}

export default api
