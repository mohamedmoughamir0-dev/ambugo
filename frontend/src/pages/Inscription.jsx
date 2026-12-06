import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from 'react-oidc-context'
import api, { messageErreur } from '../api.js'

const ROLES = [
  { valeur: 'CLIENT', libelle: 'Client' },
  { valeur: 'AMBULANCIER', libelle: 'Ambulancier' },
  { valeur: 'GESTIONNAIRE_CLINIQUE', libelle: 'Clinique' },
]

const VIDE = { nom: '', prenom: '', email: '', telephone: '', motDePasse: '', matricule: '' }

export default function Inscription() {
  const auth = useAuth()
  const [role, setRole] = useState('CLIENT')
  const [form, setForm] = useState(VIDE)
  const [erreur, setErreur] = useState('')
  const [chargement, setChargement] = useState(false)
  const [cree, setCree] = useState(null)

  const changer = (champ) => (e) => setForm({ ...form, [champ]: e.target.value })

  async function envoyer(e) {
    e.preventDefault()
    setErreur('')
    setChargement(true)
    try {
      const { data } = await api.post('/users/inscription', { ...form, role })
      setCree(data)
    } catch (err) {
      setErreur(messageErreur(err))
    } finally {
      setChargement(false)
    }
  }

  if (cree) {
    const actif = cree.statut === 'ACTIF'
    return (
      <div className="page-centre">
        <div className="carte">
          <h1 className="logo">AmbuGo</h1>
          <div className="info">
            {actif
              ? 'Votre compte est créé. Vous pouvez vous connecter.'
              : "Votre compte est créé. Il sera actif dès qu'un administrateur l'aura validé."}
          </div>
          {actif && (
            <button onClick={() => auth.signinRedirect({ login_hint: cree.email })}>Se connecter</button>
          )}
          <Link className="bouton-secondaire" to="/">Retour à l'accueil</Link>
        </div>
      </div>
    )
  }

  return (
    <div className="page-centre">
      <form className="carte" onSubmit={envoyer}>
        <h1 className="logo">AmbuGo</h1>
        <p className="sous-titre">Créer un compte</p>

        <div className="choix-role">
          {ROLES.map((r) => (
            <button key={r.valeur} type="button"
              className={role === r.valeur ? 'actif' : ''}
              onClick={() => setRole(r.valeur)}>
              {r.libelle}
            </button>
          ))}
        </div>

        {erreur && <div className="erreur">{erreur}</div>}

        <div className="ligne">
          <div>
            <label>Nom</label>
            <input value={form.nom} onChange={changer('nom')} required />
          </div>
          <div>
            <label>Prénom</label>
            <input value={form.prenom} onChange={changer('prenom')} required />
          </div>
        </div>

        <label>Email</label>
        <input type="email" value={form.email} onChange={changer('email')} required />

        <label>Téléphone</label>
        <input value={form.telephone} onChange={changer('telephone')} placeholder="06…" />

        {role === 'AMBULANCIER' && (
          <>
            <label>Matricule (agrément)</label>
            <input value={form.matricule} onChange={changer('matricule')} required />
          </>
        )}

        <label>Mot de passe</label>
        <input type="password" value={form.motDePasse} onChange={changer('motDePasse')} minLength={8} required />

        {role !== 'CLIENT' && (
          <p className="note">Votre compte sera vérifié par un administrateur avant activation.</p>
        )}

        <button type="submit" disabled={chargement}>
          {chargement ? 'Création…' : "S'inscrire"}
        </button>

        <p className="lien">
          Déjà un compte ? <a href="#" onClick={(e) => { e.preventDefault(); auth.signinRedirect() }}>Se connecter</a>
        </p>
      </form>
    </div>
  )
}
