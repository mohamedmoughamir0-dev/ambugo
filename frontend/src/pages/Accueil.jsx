import { Link, Navigate } from 'react-router-dom'
import { useAuth } from 'react-oidc-context'
import Avertissement from '../components/Avertissement.jsx'

export default function Accueil() {
  const auth = useAuth()

  if (auth.isAuthenticated) return <Navigate to="/espace" replace />

  return (
    <div className="page-centre">
      <div className="carte">
        <h1 className="logo">AmbuGo</h1>
        <p className="sous-titre">Transport sanitaire privé : trouvez un ambulancier près de chez vous.</p>

        <button onClick={() => auth.signinRedirect()} disabled={auth.isLoading}>
          Se connecter
        </button>
        <Link className="bouton-secondaire" to="/inscription">Créer un compte</Link>

        <Avertissement />
      </div>
    </div>
  )
}
