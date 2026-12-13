# Fonctionnalités

Paliers proposés: **MVP** (utilisable pour courir), **v1** (appli complète), **Plus tard**.
Le périmètre précis du MVP, qui fait foi, est dans [MVP.md](MVP.md). « MVP montre » = juste après le MVP téléphone.

## Course (enregistrement)

| Fonction | Palier |
|---|---|
| Chrono, distance, allure, durée, dénivelé via GPS | MVP |
| Auto-pause, enregistrement écran verrouillé (foreground service) | MVP |
| Mode tapis (sans GPS) | MVP |
| Garder l'écran allumé (option) | MVP |
| Passer l'intervalle en cours, passer l'échauffement / le retour au calme | MVP |
| Verrouillage d'écran pendant la course | MVP |
| Intervalle précédent / suivant, revenir à l'échauffement, recommencer l'intervalle | MVP |
| Terminer en avance: enregistrer ou supprimer | MVP |
| 3 styles d'affichage de séance: Focus, Chronologie, Complet | MVP |
| Tours manuels et automatiques | v1 |
| Cibles d'allure ou de FC avec alerte | v1 |
| Cadence, longueur de foulée (capteurs montre) | Plus tard |

## Audio et retours

| Fonction | Palier |
|---|---|
| Voix on/off, volume de voix | MVP |
| Bips on/off, compte à rebours | MVP |
| Vibrations téléphone / montre on/off, intensité | MVP |
| Mode musique: Superposer / Baisser / Pause | MVP |
| Encouragements en milieu de course, rappel du temps | v1 |
| Choix de la voix / langue TTS | v1 |

## Programmes et plans

| Fonction | Palier |
|---|---|
| Pré-C25K, C25K, Pont vers 10K, C210K | MVP |
| Coureur d'une heure et programmes avancés | v1 |
| Course libre (sans programme) | MVP |
| Point de départ libre (n'importe quel programme, semaine, jour) | MVP |
| Questionnaire "Où en es-tu ?" qui propose le bon point de départ | MVP |
| Constructeur de séances (échauffement, blocs répétés, récup, retour au calme) | v1 |
| Calendrier, glisser-déposer, rappels | v1 |
| Plans par objectif et date de course (10K en 55 min…) | v1 |
| Plan adaptatif: séance ratée, le plan se recale; ressenti post-séance | v1 |
| Partage/import de plans (fichier JSON) | v1 |

## Données et santé

| Fonction | Palier |
|---|---|
| Historique (par date / par programme), détail de séance, tours | MVP |
| Tracé GPS sans fond de carte (fin de séance et détail) | MVP |
| Calendrier mensuel (faites / prévues), replanifier une séance | v1 |
| Choisir un jour de programme: valide/annule automatiquement les séances intermédiaires | MVP |
| Écriture Health Connect (Google Health) | MVP |
| Records personnels | v1 |
| Export GPX/FIT, import GPX | v1 |
| Zones FC et allure, VDOT, prédicteur de temps de course | v1 |
| Charge d'entraînement, alerte hausse de volume > 10 %/semaine | Plus tard |
| Suivi des chaussures (km) | Plus tard |
| Carte (MapLibre + OSM) | Plus tard |
| Météo | Plus tard |

## Guide

| Fonction | Palier |
|---|---|
| Page Guide / FAQ (comme C2K): échauffement, allure, respiration, blessures, quand passer à la semaine suivante | v1 |
| Conseil de la semaine affiché dans le programme et dans l'aperçu de séance | MVP |

## Gamification (légère)

| Fonction | Palier |
|---|---|
| Objectif **hebdomadaire** (pas de série quotidienne), jours de repos qui ne cassent rien | MVP |
| **Rangs** Fer → Diamant (divisions III/II/I) avec logo de coureur, progression par calories cumulées | MVP |
| Poids de l'utilisateur pour estimer les calories sans montre | MVP |
| Animation de passage de rang, montre et téléphone (D59) | Fait |
| Équivalences: tours de piste, total couru | MVP |
| Écran de fin de séance qui célèbre (stats, XP, badge) | MVP |
| Badges de jalons (1re minute de course continue, 1er 5K, 1er 10K…) | v1 |
| Chemin visuel de progression entre programmes | MVP |
| Défis personnels (battre son temps, ghost de sa séance passée) | Plus tard |

## Montre (Wear OS)

| Fonction | Palier |
|---|---|
| Enregistrement autonome sans téléphone (Health Services: GPS, cardio, distance, calories) (D51) | Fait, à tester |
| Séance guidée par vibrations (une par phase) et voix dans les écouteurs Bluetooth (D50, D52) | Fait, à tester |
| Course au centre, pause / arrêt à gauche, aperçu à droite; heure en haut; arc avec son rond (D50) | Fait, à tester |
| Écran au repos (always-on), activité en cours avec la mascotte dans la bulle du cadran (D55) | Fait, à tester |
| Tuile « Séance du jour » (D55) | Fait, à tester |
| Zones cardio (5 zones, FC max selon l'âge) (D54) | Fait, à tester |
| La montre avance seule dans le programme; synchro quand le téléphone revient, sans doublon (D51) | Fait, à tester |
| Réglages hérités du téléphone (D52) | Fait, à tester |
| « Ouvrir sur la montre » depuis le téléphone (D53) | Fait, à tester |
| Écriture Health Connect par le téléphone seul | Fait, à tester |
| Suivre la séance de la montre sur le téléphone: même écran, voix, commandes dans les deux sens (D56) | Fait |

## Autorisations et batterie (décisions D32 à D35)

| Fonction | Palier |
|---|---|
| Suivi GPS **optionnel, désactivé par défaut**: la position n'est demandée qu'en l'activant (remplace le « mode tapis ») | Fait (D49) |
| Écran d'introduction après « Où en es-tu ? »: explique et propose, avec un interrupteur par fonction (GPS, Health Connect, rappels), la boîte système n'apparaissant qu'à l'activation | v1 |
| État de la batterie dans Réglages (« Sans restriction » ou « À corriger ») + bouton vers le réglage Android + guide au premier usage du GPS | v1 |
| Rappels de séance (notifications), proposés à l'introduction et demandés à l'activation, avec le calendrier | v1 |

## Retours de la première sortie (décisions D36 à D40)

| Fonction | Palier |
|---|---|
| Couleurs des phases: course vert plein, marche jaune, échauffement / retour au calme neutre; écran de course teinté par la phase; pastille d'icône par phase; hauteurs différentes dans la barre | Fait (écran de course), reste des écrans à la refonte v2 |
| Fin de séance: un seul bouton jaune qui pulse, puce « Séance terminée », anneau plein avec coche | Fait |
| Bips au volume maximum par défaut + réglage de volume des bips | Fait |
| Signal de départ et d'arrivée (désactivable) | Fait |
| Plus de bip de changement de phase quand le compte à rebours est actif (gardé s'il est coupé) | Fait |
| Compteur des marches (« Marche · 3 / 6 »), comme pour les courses | Fait |
| Toucher « Ensuite » (Focus) ouvre la Chronologie (D41) | Fait |
| Aperçu: le bloc qui se répète, « 2 × » (D42) | Fait |
| Chronologie: toucher une barre ou une ligne y va, avec Annuler; barre qui défile pour les longues séances (D42) | Fait |
| Glisser entre les styles de course et entre les onglets (D42) | Fait |
| Accueil pendant une séance laissée en cours: la carte du jour devient « Reprendre » (bouton blanc qui clignote) | Fait |
| Réglage « Verrouiller l'écran au départ » (désactivé par défaut) | Fait |
| Écran verrouillé: invisible par-dessus la course, il se montre (verre dépoli sur l'écran flouté) quand on le règle ou qu'on touche l'écran; on glisse pour ouvrir | Fait |
| Choisir une intensité de vibration fait vibrer à cette intensité | Fait |
| Toucher l'onglet déjà ouvert met en avant l'action (Démarrer, programme en cours) au lieu de recharger | Fait |
| Une seule séance à la fois: en démarrer une autre propose de reprendre celle en cours (D43) | Fait |
| Mode tapis et mode musique figés pendant une séance (D43) | Fait |
| Accueil: « Arrêter la séance » sous « Reprendre », même feuille qu'en course (D43) | Fait |
| Aperçu « 2 × » revu: groupes, icône répéter et « × 2 » (D47) | Fait |
| Animation du retour en arrière: glissement court avec fondu, au geste aussi (D46) | Fait |
| Tours de l'historique sur deux lignes (le nom ne se coupe plus) | Fait |
| Notification de séance visible (plus « silencieuse ») (D46) | Fait |
| Accueil: chrono en grand, « En cours / En pause / Plan terminé », « Retour à la séance » (D46) | Fait |
| Séance oubliée: notification « Séance terminée », relance à 10 min puis toutes les 30 min, « Couper à la fin / Tout garder / Supprimer » (D44) | Fait |
| « Démarrer » ouvre l'aperçu, « C'est parti » lance; dans un programme, toucher un jour montre la séance avant toute question (D45) | Fait |
| Aperçu par groupes: icône répéter et « × 2 » sur chaque bloc répété, le reste à sa place (D47) | Fait |
| Aperçu: « Où cours-tu cette séance ? Dehors (GPS) / Tapis » pour la séance seule, à partir du réglage par défaut; bouton et choix fixés en bas; icône GPS sur l'écran de course (D48) | Fait |

## À faire plus tard (notés le 2026-11-17)

| Sujet | Idée retenue | Quand |
|---|---|---|
| **Écran d'introduction (D33)** | Présenter GPS, Health Connect et rappels avec un interrupteur chacun, après « Où en es-tu ? » | Refonte après la montre et la v1 |
| **Batterie (D35)** | État « Sans restriction / À corriger » dans Réglages et guide au premier GPS. Peu utile sur Pixel; à faire si des utilisateurs d'autres marques perdent des séances | Quand le besoin apparaît |
| **Séances en double dans Health** | La détection automatique de la Pixel Watch écrit sa course, openRun écrit la sienne; une appli ne peut supprimer que ses propres données. **Fait (0.2.1)**: les séances de la montre sont déclarées « montre », et l'heure de fin compte les pauses. **À faire**: en activant « Écrire dans Health », une fenêtre prévient que si la montre détecte les courses toute seule, elles peuvent apparaître deux fois, et laisse choisir. Puis, avec l'autorisation de lire les séances, repérer une course d'une autre appli qui recouvre la nôtre et retirer la nôtre si la personne préfère garder celle de la montre | À reprendre |
| **Plus de mesures de la montre** | Vérifié sur la Pixel Watch 4 le 2026-12-13: Health Services donne aux autres applis la cadence, la longueur de foulée, le temps de contact au sol, l'oscillation et le ratio verticaux, le dénivelé, l'allure et les pas (sur tapis: cadence, allure, pas, cardio seulement). À enregistrer pendant la course, à montrer dans le détail et à écrire dans Health Connect (cardio, cadence, vitesse). Le temps par zone cardio se calcule chez nous. Restent propres à Google: charge cardio, aptitude, minutes en zone active | À proposer en premier |
| **Allure de course seule** | L'allure moyenne d'openRun compte toute la séance, marche et échauffement compris; Health ne garde souvent que la partie courue (9:30 contre 8:30). Montrer les deux: allure des courses (déjà mesurée par phase) et allure totale | Avec les mesures |
| **Ouvrir la séance dans Health** | Dans le détail d'une séance, le cadre « données de la montre » ouvre l'appli de la montre (Health). Ouvrir l'appli est simple; aucun lien documenté vers une séance précise. Prévoir les autres marques (Samsung Health) et l'appli absente | Plus tard |
| **Raccourcir une séance depuis l'historique** | Dans le détail, couper la fin d'une séance enregistrée trop longue (temps, distance, tracé) | v1 |
| **Export / import des données** | Sauvegarde complète en JSON et tracés en GPX, par le sélecteur de fichiers d'Android (Drive, dossier… au choix de l'utilisateur). Pas de synchro automatique avec un compte (D3, D9) | v1 |
| **Montre: look à reprendre** | Départ et GPS comme l'appli Exercice de la Pixel Watch; léger effet de réduction en haut et en bas des listes au défilement (écran rond, à garder compatible avec d'autres montres); bilan à embellir (mascotte au lieu des émojis) | Avec le design montre |
| **Montre: arc autour de l'écran et « Ensuite »** | Retirés pour l'instant (pas au point): l'arc de l'intervalle en calque sur les trois pages avec son rond, et la phase suivante sous le chrono. À redessiner ensemble | Avec le design montre |
| **Conseils plus concrets** | Un seul conseil générique par semaine, relu à chaque séance. Les lier à la séance du jour et au dernier ressenti (« ta plus longue course jusqu'ici »), avec la page Guide | Plus tard |
| **Bips fabriqués par openRun** | Le son actuel va bien, mais son volume est plafonné par celui de la musique: un son plus perçant, généré par nous | Plus tard |
| **Optimisation batterie** | Téléphone et montre, pas de problème constaté. Mesurer une vraie sortie d'abord. Suspects: écran gardé allumé par défaut, état recalculé 4 fois par seconde même écran éteint, copie de secours qui réécrit tout le tracé toutes les 15 s | Plus tard |
| **Écran Parcours** | À revoir entièrement avec l'auteur (contenu et présentation) | Plus tard |
| **Comment m'habiller** | Bouton dans l'aperçu ou l'accueil. La personne choisit une **tranche de température** (et pluie ou vent); openRun propose des vêtements, un par un, comme un inventaire, avec de petites images. Rien ne sort du téléphone. Un mode automatique (météo) seulement si on l'active. La mascotte habillée en bonus | Plus tard |
| **Page des rangs** | Toucher son rang ouvre l'échelle complète et où on en est | Plus tard |
| **Refonte graphique** | S'inspirer de l'appli Health de Google (grandes formes rondes, tuiles de couleur, capture de l'auteur du 2026-12-13) | Plus tard, avec la refonte |
| **Séance du téléphone vue de la montre** | Aujourd'hui la montre affiche seulement « Séance en cours sur ton téléphone ». La suivre et la commander depuis la montre, comme dans l'autre sens | Selon l'usage |

## Paramètres

Langue, unités, thème (clair, sombre, système), couleurs dynamiques, audio (voir BIBLE.md), garder l'écran allumé, mode tapis, auto-pause, Health Connect, exclusion batterie guidée, export/sauvegarde des données.

## Questions ouvertes

- Questionnaire de départ: combien de questions, et quelles réponses mènent à quel programme ?
- Plan adaptatif: quelles règles exactes, et quand refuser de monter la charge ?
- Seuils de calories par rang et par division; liste de badges.
- Planning: plusieurs séances le même jour (décidé en principe), et comment le calendrier se cale sur un programme.
- Annulation des séances validées automatiquement quand on saute des jours d'un programme: où et comment ?
