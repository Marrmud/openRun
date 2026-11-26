# Changelog

## 0.1.1

Correctif important et premier lot de la refonte, après trois semaines de séances réelles.

- **Corrigé: l'appli plantait en boucle à l'ouverture** quand une séance avec GPS avait continué après la fin (Health
  Connect refusait son tracé). Une séance refusée par Health Connect ne peut plus faire tomber l'appli.
- Nouvelle identité: mascotte, couleurs du logo, polices Fredoka et Roboto Flex, badges de rang.
- Écran de course: course en vert, marche en jaune, échauffement et retour au calme en gris, avec une icône par phase;
  tout l'écran prend la couleur de la phase. Les marches sont numérotées comme les courses.
- Fin de séance: un seul bouton jaune qui pulse, qui enregistre et ouvre le bilan.
- Bips plus forts, avec leur propre volume, et un signal de départ et d'arrivée. Plus de bip de changement juste après
  le 3, 2, 1.
- Chronologie touchable: toucher un intervalle y va, avec « Annuler ». On glisse entre les styles de course et entre
  les onglets.
- Séance oubliée: notification « Séance terminée », relance « Tu cours toujours ? » après 10 min, et à l'enregistrement
  « Couper à la fin du plan / Tout garder / Supprimer ».
- On voit la séance avant de la lancer: « Démarrer » ouvre l'aperçu, « C'est parti » la lance.
- Une seule séance à la fois; mode tapis et mode musique figés pendant la course; « Arrêter la séance » depuis
  l'accueil, où la séance en cours montre son chrono en grand.
- Notification de séance visible (elle était rangée dans les silencieuses), retour en arrière en glissement.

## 0.1.0 (premier jet)

Première version utilisable, sur téléphone.

- Programmes guidés (Pré-C25K, Du canapé au 5 km, Pont vers 10K, Du canapé au 10 km), course libre, choix libre du
  point de départ.
- Écran de course en trois styles, voix / bips / vibrations réglables, modes musique Superposer / Baisser / Pause.
- Rangs Fer à Diamant selon les calories, objectif hebdomadaire, historique, détail d'une séance avec tracé.
- Écriture dans Health Connect.
- Reprise d'une séance interrompue.
- Licence GPL-3.0 ou plus.
