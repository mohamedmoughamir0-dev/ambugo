import { WebStorageStateStore } from 'oidc-client-ts'

// VITE_KEYCLOAK_URL se met dans frontend/.env.local (non commité) pour utiliser le serveur partagé
const KEYCLOAK_BASE = import.meta.env.VITE_KEYCLOAK_URL || 'http://localhost:8080'
export const KEYCLOAK_URL = `${KEYCLOAK_BASE}/realms/ambugo`
export const CLIENT_ID = 'ambugo-frontend'

export const oidcConfig = {
  authority: KEYCLOAK_URL,
  client_id: CLIENT_ID,
  redirect_uri: `${window.location.origin}/espace`,
  post_logout_redirect_uri: window.location.origin,
  scope: 'openid profile email',
  userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  // Après le retour de Keycloak, on enlève ?code=...&state=... de l'URL
  onSigninCallback: () => {
    window.history.replaceState({}, document.title, window.location.pathname)
  },
}

/** Rôles AmbuGo contenus dans le token (realm_access.roles). */
export function rolesDuToken(user) {
  if (!user?.access_token) return []
  try {
    const payload = JSON.parse(atob(user.access_token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return payload.realm_access?.roles ?? []
  } catch {
    return []
  }
}
