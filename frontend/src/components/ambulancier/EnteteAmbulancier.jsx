import { useAuth } from 'react-oidc-context'
import { TYPES } from '../MesDemandes.jsx'

/**
 * En-tête sombre des écrans ambulancier (maquette AmbAccueil).
 * Pas de société : la première ligne montre l'immatriculation et le type de l'ambulance.
 */
export default function EnteteAmbulancier({ ambulance }) {
  const auth = useAuth()
  const prenom = auth.user?.profile?.given_name || ''

  return (
    <header className="entete-ecran sombre">
      <div>
        <div className="sous-titre-ecran">
          {ambulance ? `${ambulance.immatriculation} · ${TYPES[ambulance.type]}` : 'Ambulancier'}
        </div>
        <h1>Bonjour {prenom}</h1>
      </div>
      <button className="lien-entete" onClick={() => auth.signoutRedirect()}>Se déconnecter</button>
    </header>
  )
}
