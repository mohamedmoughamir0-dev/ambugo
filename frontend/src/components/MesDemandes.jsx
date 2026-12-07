import { useEffect, useState } from 'react'
import api, { messageErreur } from '../api.js'

export const STATUTS = {
  EN_ATTENTE_OFFRES: "En attente d'offres",
  CONFIRMEE: 'Confirmée',
  EN_COURS: 'En cours',
  TERMINEE: 'Terminée',
  ANNULEE: 'Annulée',
}

export const TYPES = { ASSIS: 'Assis', ALLONGE: 'Allongé', MEDICALISE: 'Médicalisé' }

function formaterDate(iso) {
  return new Date(iso).toLocaleString('fr-FR', { dateStyle: 'medium', timeStyle: 'short' })
}

/**
 * Liste des demandes du client connecté (la plus récente en premier).
 * `rafraichir` change à chaque nouvelle demande, ce qui recharge la liste.
 */
export default function MesDemandes({ rafraichir }) {
  const [demandes, setDemandes] = useState(null)
  const [erreur, setErreur] = useState('')

  useEffect(() => {
    api.get('/demandes/mes-demandes')
      .then(({ data }) => setDemandes(data))
      .catch((err) => setErreur(messageErreur(err)))
  }, [rafraichir])

  async function annuler(id) {
    if (!window.confirm('Annuler cette demande ?')) return
    setErreur('')
    try {
      const { data } = await api.put(`/demandes/${id}/annuler`)
      setDemandes((liste) => liste.map((d) => (d.id === id ? data : d)))
    } catch (err) {
      setErreur(messageErreur(err))
    }
  }

  return (
    <section className="validation">
      <h2>Mes demandes</h2>
      {erreur && <div className="erreur">{erreur}</div>}
      {demandes === null && !erreur && <p className="note">Chargement…</p>}
      {demandes?.length === 0 && <p className="note">Vous n'avez encore fait aucune demande.</p>}

      {demandes?.map((d) => (
        <div key={d.id} className="demande">
          <div>
            <div>
              <b>{d.adresseDepart}</b> → <b>{d.adresseDestination}</b>
            </div>
            <div className="note">
              {formaterDate(d.dateSouhaitee)} · {TYPES[d.typeTransport]}
              <span className={`statut statut-${d.statut}`}>{STATUTS[d.statut]}</span>
            </div>
          </div>
          {d.statut === 'EN_ATTENTE_OFFRES' && (
            <button className="petit refuser" onClick={() => annuler(d.id)}>Annuler</button>
          )}
        </div>
      ))}
    </section>
  )
}
