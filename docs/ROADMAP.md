# Roadmap

Principe: petites tranches testables, la logique d'abord (`core/` pur + tests), l'UI ensuite.

| Phase | Contenu | Livrable |
|---|---|---|
| 0. Cadrage | Vision, décisions, features, design | Ce dossier (en cours) |
| 1. Maquettes | Téléphone v0, puis affinage dans Claude Design, puis montre | `mockups/` validées |
| *MVP* | Périmètre et tranches T0 à T7 détaillés dans [MVP.md](MVP.md). **Téléphone seul**; spike technique en premier. | Voir MVP.md |
| 2. Fondations | Repo Android, module `core/`, modèle de séance (blocs, intervalles), programmes C25K/C210K en données | Tests verts, pas encore d'UI |
| 3. Course (téléphone) | Foreground service GPS, minuteur d'intervalles, audio (voix, bips, vibrations, modes musique), écrans Focus/Chronologie/Complet | Une séance C25K faisable en vrai |
| 4. Parcours et historique | Point de départ libre, accueil, historique, fin de séance + XP | MVP téléphone |
| 5. Santé | Écriture Health Connect | Séance visible dans Google Health |
| 6. Montre | Appli Wear OS autonome (Health Services, vibrations, voix Bluetooth, tuile, zones cardio), synchro avec le téléphone (D50 à D55): **utilisée en vrai depuis deux semaines**. Séance commune aux deux écrans (D56 à D60): écrite, à éprouver | MVP montre (Pixel Watch 4) |
| 6bis. Permissions en contexte | GPS optionnel (désactivé par défaut, position demandée en choisissant « Dehors »), notification demandée au premier départ: **fait** (D49). Écran d'introduction et batterie: plus tard | Aucune autorisation demandée sans que l'utilisateur ait activé la fonction |
| 6ter. Ordre choisi (2026-11-26) | Montre, puis la v1, puis une **refonte de l'appli** sur certains points (avec l'écran d'introduction), une fois le C25K de l'auteur terminé | |
| 7. v1 | Constructeur de séances, calendrier, plans par objectif, adaptatif, zones/VDOT, export | Appli complète |
| 8. Diffusion | Guide d'installation, F-Droid, autres Wear OS | Release publique |
| 9. Plus tard | Carte (fin de séance et détail), charge, chaussures, page Guide/FAQ enrichie, iOS/Apple Watch | |
