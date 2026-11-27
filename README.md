# IngéNotes 📝

Application Android de **prise de notes manuscrites au stylet**, pensée pour les
**ingénieurs et étudiants** sur **tablette** : un cahier par matière, des pages
quadrillées/lignées, la sensibilité à la pression du stylet et l'export d'images.

## Fonctionnalités

- **Matières colorées** : Mathématiques, Physique, Chimie, Informatique, Mécanique,
  Électronique, Dessin technique, Général — ajout, renommage, suppression illimités.
- **Notes multi-pages** par matière, avec titre, résumé texte et recherche plein texte.
- **Écriture au stylet** (ou au doigt) avec **sensibilité à la pression**, rejet de paume
  et mode « stylet uniquement ».
- **Outils** : stylo (6 couleurs, 3 épaisseurs), surligneur translucide, gomme,
  annuler/rétablir.
- **Fonds de page** : quadrillé 5 mm, ligné avec marge, pointillé, blanc.
- **Export PNG** de chaque page vers `Images/IngeNotes` (galerie).
- **Sauvegarde automatique** locale (aucune permission, aucun compte, 100 % hors ligne).

## Obtenir l'APK

1. Le workflow **Build APK** (`.github/workflows/build-apk.yml`) compile
   `app-debug.apk` à chaque push sur `main`/`master`.
2. Ouvrez l'onglet **Actions** du dépôt → dernier run **Build APK** →
   artefact **IngeNotes-debug-apk** → téléchargez.
3. Sur la tablette : ouvrez l'APK (autoriser « installer des applications inconnues »).

## Compiler soi-même

- Ouvrir le dossier dans **Android Studio** (Koala ou plus récent), puis
  **Build ▸ Build APK(s)** ; ou en ligne de commande : `gradle assembleDebug`.

## Structure technique

- Kotlin, SDK min 26 / target 34, vues XML (aucune dépendance exotique).
- `InkView` : vue d'encre personnalisée (pression, gomme du stylet, hit-testing d'effacement).
- Stockage : fichiers JSON dans l'espace privé de l'application (`Store`).
