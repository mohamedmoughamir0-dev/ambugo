import { useEffect } from 'react'
import { useAuth, hasAuthParams } from 'react-oidc-context'

/** Si l'utilisateur n'est pas connecté, on l'envoie sur la page de connexion Keycloak. */
export default function RouteProtegee({ children }) {
  const auth = useAuth()

  useEffect(() => {
    if (!auth.isLoading && !auth.isAuthenticated && !auth.activeNavigator && !hasAuthParams()) {
      auth.signinRedirect()
    }
  }, [auth.isLoading, auth.isAuthenticated, auth.activeNavigator])

  if (auth.error) {
    return <div className="page-centre"><div className="carte erreur">Erreur de connexion : {auth.error.message}</div></div>
  }
  if (!auth.isAuthenticated) {
    return <div className="page-centre"><p className="sous-titre">Chargement…</p></div>
  }
  return children
}
