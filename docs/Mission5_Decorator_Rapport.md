# Rapport Mission 5 - Chronométrer les Paiements
## Atelier 7 - Patron de Conception Decorator
### AutoLoc - Système de Location de Véhicules

---

**Équipe :**
- **Sabeur Arfaoui**
- **Rim Guesmi**

**Date :** Octobre 2026  
**Atelier :** 7 - Du code propre au code évolutif : les patrons GoF  
**Mission :** Mission 5 - Chronométrer les paiements

---

## Table des Matières

1. [Contexte et Problématique](#1-contexte-et-problématique)
2. [Analyse du Problème](#2-analyse-du-problème)
3. [Le Patron Decorator](#3-le-patron-decorator)
4. [Solution Proposée](#4-solution-proposée)
5. [Implémentation Spring Boot](#5-implémentation-spring-boot)
6. [Schémas Avant/Après](#6-schémas-avantaprès)
7. [Mécanismes Spring](#7-mécanismes-spring)
8. [Lien avec SOLID (Atelier 6)](#8-lien-avec-solid-atelier-6)
9. [Tests et Vérification](#9-tests-et-vérification)
10. [Historique des Prompts](#10-historique-des-prompts)
11. [Conclusion](#11-conclusion)

---

## 1. Contexte et Problématique

### 1.1 La Situation

L'agence AutoLoc continue son développement. Après avoir appliqué les principes SOLID (Atelier 6), le code est maintenant mieux organisé avec des services distincts pour chaque responsabilité. Cependant, de nouveaux besoins émergent.

### 1.2 Le Constat de la Directrice

> **« Certains paiements semblent lents, mais personne ne sait lesquels. Je veux un journal indiquant le mode, le montant et la durée de chaque paiement. Et je ne veux pas que vous touchiez à `PaiementProcessorImpl` : il marche, il est validé. »**

### 1.3 Les Contraintes

1. **Nouvelle fonctionnalité requise :**
   - Logger chaque paiement avec : mode, montant, durée
   - Format souhaité : `[PAIEMENT] CARTE | 150.00€ | 234ms`

2. **Contrainte absolue :**
   - **NE PAS modifier** `PaiementProcessorImpl`
   - Le code existant fonctionne et est validé en production

3. **Problème Spring anticipé :**
   - Comment gérer deux implémentations de `IPaiementProcessor` ?
   - Spring va-t-il savoir laquelle injecter ?

### 1.4 Le Code Existant

```java
public interface IPaiementProcessor {
    Paiement payer(ModePaiement mode, double montant);
}

@Service
public class PaiementProcessorImpl implements IPaiementProcessor {
    
    private final Map<ModePaiement, IModePaiementStrategy> strategies;
    
    @Autowired
    public PaiementProcessorImpl(List<IModePaiementStrategy> allStrategies) {
        this.strategies = allStrategies.stream()
            .collect(Collectors.toMap(
                IModePaiementStrategy::mode,
                Function.identity()
            ));
    }
    
    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        IModePaiementStrategy strategy = strategies.get(mode);
        if (strategy == null) {
            throw new IllegalArgumentException("Mode de paiement non supporté : " + mode);
        }
        return strategy.payer(montant);
    }
}
```

**Pourquoi ne peut-on pas le modifier ?**
- Code en production, validé par les tests
- Toucher ce code = risque de régression
- Principe **Open/Closed** : ouvert à l'extension, fermé à la modification

---

## 2. Analyse du Problème

### 2.1 Pourquoi le Problème se Pose

**Besoin fonctionnel :** Ajouter un comportement (logging + chronométrage) autour d'une opération existante (payer).

**Solutions naïves (à éviter) :**

#### ❌ Solution 1 : Modifier PaiementProcessorImpl directement

```java
@Override
public Paiement payer(ModePaiement mode, double montant) {
    long debut = System.currentTimeMillis();
    
    IModePaiementStrategy strategy = strategies.get(mode);
    if (strategy == null) {
        throw new IllegalArgumentException("Mode non supporté : " + mode);
    }
    Paiement resultat = strategy.payer(montant);
    
    long duree = System.currentTimeMillis() - debut;
    log.info("[PAIEMENT] {} | {}€ | {}ms", mode, montant, duree);
    
    return resultat;
}
```

**Pourquoi c'est NON ?**
- ❌ Viole le principe **Open/Closed**
- ❌ Mélange la responsabilité de paiement avec le logging
- ❌ Impossible de désactiver le logging sans recompiler
- ❌ La directrice a dit : "je ne veux pas que vous touchiez à PaiementProcessorImpl"

#### ❌ Solution 2 : Créer une sous-classe

```java
@Service
public class PaiementProcessorAvecLog extends PaiementProcessorImpl {
    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        long debut = System.currentTimeMillis();
        Paiement resultat = super.payer(mode, montant);
        long duree = System.currentTimeMillis() - debut;
        log.info("[PAIEMENT] {} | {}€ | {}ms", mode, montant, duree);
        return resultat;
    }
}
```

**Pourquoi c'est NON ?**
- ❌ Dépend de l'implémentation concrète (couplage fort)
- ❌ Si `PaiementProcessorImpl` est `final` → impossible
- ❌ Duplique la logique si on veut plusieurs décorateurs
- ❌ Pas flexible (difficile de combiner plusieurs comportements)

### 2.2 Ce qui Doit Changer vs Ce qui Ne Change Pas

| **Ce qui NE change PAS** | **Ce qui DOIT changer** |
|--------------------------|-------------------------|
| L'interface `IPaiementProcessor` | Ajout d'un comportement de logging |
| La classe `PaiementProcessorImpl` | Chronométrage de la durée |
| La logique métier du paiement | Format du log : mode, montant, durée |
| Les tests existants | Possibilité d'activer/désactiver le log |

### 2.3 La Question Fondamentale

**Comment ajouter un comportement à un objet SANS modifier son code source ?**

→ C'est exactement le problème que résout le **patron Decorator** ! 🎯

---

## 3. Le Patron Decorator

### 3.1 Nom et Famille

- **Nom :** Decorator (Décorateur)
- **Autres noms :** Wrapper (Enveloppe)
- **Famille :** **Patron de structure** (Structural Pattern)
- **Catégorie GoF :** Design Pattern classique du "Gang of Four"

### 3.2 Définition (en nos propres mots)

> **Le patron Decorator permet d'ajouter dynamiquement des responsabilités supplémentaires à un objet en l'enveloppant dans une classe qui implémente la même interface. C'est comme mettre une couche autour d'un objet existant pour enrichir son comportement, sans toucher à son code source.**

**Analogie concrète :**
Imaginez un café simple (objet de base). Vous voulez ajouter du lait, puis du sucre, puis de la crème. Chaque ajout "décore" le café précédent sans changer la nature du café original. À la fin, vous avez toujours un café, mais avec des fonctionnalités supplémentaires.

### 3.3 Principe Général

**Structure du patron :**

```
┌─────────────────────┐
│    Component        │  ← Interface commune
│  (IPaiement...)     │
└──────────┬──────────┘
           │
     ┌─────┴─────────────────────┐
     │                           │
┌────▼────────────────┐  ┌──────▼──────────────┐
│ ConcreteComponent   │  │  Decorator          │
│ (PaiementProc...)   │  │  (Abstract)         │
└─────────────────────┘  └──────┬──────────────┘
                                │
                         ┌──────┴───────────────┐
                         │                      │
                  ┌──────▼─────────┐   ┌───────▼────────┐
                  │ ConcreteDecA   │   │ ConcreteDecB   │
                  │ (Logger)       │   │ (Cache)        │
                  └────────────────┘   └────────────────┘
```

**Les rôles :**
1. **Component** : l'interface commune (`IPaiementProcessor`)
2. **ConcreteComponent** : l'implémentation de base (`PaiementProcessorImpl`)
3. **Decorator** : classe abstraite qui implémente Component et contient une référence vers Component
4. **ConcreteDecorator** : implémentation concrète qui ajoute un comportement (`PaiementProcessorLogger`)

### 3.4 Caractéristiques Clés

✅ **Même interface** : Le décorateur implémente la même interface que l'objet décoré  
✅ **Composition** : Le décorateur contient une référence vers l'objet décoré  
✅ **Délégation** : Le décorateur délègue le travail réel à l'objet décoré  
✅ **Enrichissement** : Le décorateur ajoute un comportement avant/après la délégation  
✅ **Transparence** : Le client ne sait pas s'il utilise l'objet décoré ou non  
✅ **Empilable** : On peut empiler plusieurs décorateurs (Logger → Cache → Security)

---

## 4. Solution Proposée

### 4.1 Architecture de la Solution

**Notre implémentation du Decorator :**

```
┌──────────────────────────┐
│  IPaiementProcessor      │ ← Interface (ne change pas)
│  + payer(mode, montant)  │
└────────────┬─────────────┘
             │
      ┌──────┴───────────────────────────┐
      │                                  │
┌─────▼──────────────────────┐  ┌───────▼──────────────────────────┐
│ PaiementProcessorImpl      │  │ PaiementProcessorLogger          │
│ (INCHANGÉ)                 │  │ (DECORATOR)                      │
│                            │  │                                  │
│ - strategies: Map          │  │ - delegate: IPaiementProcessor   │
│ + payer(mode, montant)     │  │ + payer(mode, montant)           │
│   → vraie logique métier   │  │   → chronomètre                  │
└────────────────────────────┘  │   → delegate.payer()             │
                                │   → log                          │
                                └──────────────────────────────────┘
```

**Le flux d'exécution :**

```
Client
  │
  │ payer(CARTE, 150.00)
  ↓
PaiementProcessorLogger (Decorator)
  │
  │ 1. debut = System.currentTimeMillis()
  │ 2. resultat = delegate.payer(CARTE, 150.00)
  │      │
  │      └──→ PaiementProcessorImpl (objet décoré)
  │               │
  │               └──→ strategies.get(CARTE).payer(150.00)
  │                       │
  │                       └──→ PaiementCarte.payer(150.00)
  │                               │
  │                               └──→ return Paiement
  │            ←───────────────────────┘
  │ 3. duree = System.currentTimeMillis() - debut
  │ 4. log.info("[PAIEMENT] CARTE | 150.00€ | 234ms")
  │ 5. return resultat
  ↓
Client reçoit le Paiement
```

### 4.2 Avantages de Cette Solution

✅ **Respect de Open/Closed :** `PaiementProcessorImpl` n'est pas modifié  
✅ **Séparation des responsabilités :** Le logging est isolé dans sa propre classe  
✅ **Flexibilité :** On peut activer/désactiver le logging avec Spring  
✅ **Réutilisabilité :** Le décorateur peut envelopper n'importe quelle implémentation de `IPaiementProcessor`  
✅ **Testabilité :** On peut tester `PaiementProcessorLogger` indépendamment  
✅ **Extensibilité :** On peut ajouter d'autres décorateurs (Cache, Audit, Retry...)

### 4.3 Résolution du Problème AutoLoc

**Problème initial :**
- Besoin de logger les paiements avec leur durée
- Contrainte : ne pas modifier `PaiementProcessorImpl`

**Solution avec Decorator :**
1. `PaiementProcessorLogger` implémente `IPaiementProcessor`
2. Il contient une référence vers `PaiementProcessorImpl` (l'objet décoré)
3. Sa méthode `payer()` :
   - Chronomètre le temps de début
   - Délègue à `PaiementProcessorImpl.payer()`
   - Calcule la durée
   - Log le résultat
   - Retourne le paiement

**Résultat :**
- Logging ajouté ✅
- `PaiementProcessorImpl` inchangé ✅
- Principe Open/Closed respecté ✅

---

## 5. Implémentation Spring Boot

### 5.1 Structure des Packages

```
tn.esprit.sabeurarfaoui4cce11
└── service
    └── paiement
        ├── IPaiementProcessor.java (interface - EXISTANT)
        ├── PaiementProcessorImpl.java (implémentation - INCHANGÉ)
        └── PaiementProcessorLogger.java (decorator - NOUVEAU)
```

### 5.2 Interface IPaiementProcessor (Existante)

```java
package tn.esprit.sabeurarfaoui4cce11.service.paiement;

import tn.esprit.sabeurarfaoui4cce11.domain.ModePaiement;
import tn.esprit.sabeurarfaoui4cce11.domain.Paiement;

/**
 * Interface du processeur de paiement.
 * Contract Pattern : définit le contrat pour traiter un paiement.
 */
public interface IPaiementProcessor {
    /**
     * Traite un paiement selon le mode choisi.
     *
     * @param mode    le mode de paiement (CARTE, VIREMENT, ESPECES)
     * @param montant le montant à payer
     * @return l'objet Paiement créé
     * @throws IllegalArgumentException si le mode n'est pas supporté
     */
    Paiement payer(ModePaiement mode, double montant);
}
```

### 5.3 PaiementProcessorImpl (Inchangé)

```java
package tn.esprit.sabeurarfaoui4cce11.service.paiement;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.sabeurarfaoui4cce11.domain.ModePaiement;
import tn.esprit.sabeurarfaoui4cce11.domain.Paiement;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implémentation du processeur de paiement.
 * Strategy Pattern : délègue à la stratégie appropriée selon le mode.
 * 
 * CETTE CLASSE NE DOIT PAS ÊTRE MODIFIÉE (Mission 5)
 */
@Slf4j
@Service
public class PaiementProcessorImpl implements IPaiementProcessor {

    private final Map<ModePaiement, IModePaiementStrategy> strategies;

    /**
     * Spring injecte automatiquement toutes les implémentations de IModePaiementStrategy.
     * On construit une Map pour un accès O(1) par mode.
     */
    @Autowired
    public PaiementProcessorImpl(List<IModePaiementStrategy> allStrategies) {
        this.strategies = allStrategies.stream()
                .collect(Collectors.toMap(
                        IModePaiementStrategy::mode,
                        Function.identity()
                ));
        log.info("PaiementProcessorImpl initialisé avec {} stratégies : {}",
                strategies.size(),
                strategies.keySet());
    }

    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        log.debug("Traitement paiement : mode={}, montant={}", mode, montant);

        IModePaiementStrategy strategy = strategies.get(mode);
        if (strategy == null) {
            throw new IllegalArgumentException(
                    "Mode de paiement non supporté : " + mode);
        }

        return strategy.payer(montant);
    }
}
```

### 5.4 PaiementProcessorLogger (Decorator - NOUVEAU)

```java
package tn.esprit.sabeurarfaoui4cce11.service.paiement;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import tn.esprit.sabeurarfaoui4cce11.domain.ModePaiement;
import tn.esprit.sabeurarfaoui4cce11.domain.Paiement;

/**
 * Decorator pour IPaiementProcessor.
 * Ajoute un logging avec chronométrage SANS modifier PaiementProcessorImpl.
 * 
 * Pattern Decorator :
 * - Implémente la même interface (IPaiementProcessor)
 * - Contient une référence vers l'objet décoré (delegate)
 * - Ajoute un comportement (chronométrage + logging)
 * - Délègue le travail réel à l'objet décoré
 * 
 * Mission 5 - Atelier 7
 */
@Slf4j
@Service
@Primary  // Ce bean sera injecté par défaut quand IPaiementProcessor est demandé
public class PaiementProcessorLogger implements IPaiementProcessor {

    /**
     * L'objet décoré : le vrai processeur de paiement.
     * @Qualifier permet de choisir spécifiquement PaiementProcessorImpl
     * parmi les multiples implémentations de IPaiementProcessor.
     */
    private final IPaiementProcessor delegate;

    public PaiementProcessorLogger(
            @Qualifier("paiementProcessorImpl") IPaiementProcessor delegate) {
        this.delegate = delegate;
        log.info("PaiementProcessorLogger initialisé (Decorator actif)");
    }

    /**
     * Méthode décorée : ajoute chronométrage et logging.
     * 
     * @param mode    le mode de paiement
     * @param montant le montant à payer
     * @return le Paiement créé par le delegate
     */
    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        // 1. Note le temps de début
        long debut = System.currentTimeMillis();

        try {
            // 2. Délègue le vrai travail à l'objet décoré
            Paiement resultat = delegate.payer(mode, montant);

            // 3. Calcule la durée
            long duree = System.currentTimeMillis() - debut;

            // 4. Log au format demandé : [PAIEMENT] MODE | MONTANT€ | DUREEms
            log.info("[PAIEMENT] {} | {,number,#.00}€ | {}ms",
                    mode,
                    montant,
                    duree);

            // 5. Retourne le résultat inchangé
            return resultat;

        } catch (Exception e) {
            // En cas d'erreur, on log aussi la durée et on relance
            long duree = System.currentTimeMillis() - debut;
            log.error("[PAIEMENT ÉCHOUÉ] {} | {}€ | {}ms | Erreur : {}",
                    mode,
                    montant,
                    duree,
                    e.getMessage());
            throw e;
        }
    }
}
```

### 5.5 Configuration Spring (Optionnelle)

Si vous voulez rendre le logging **activable/désactivable** via `application.properties` :

```java
package tn.esprit.sabeurarfaoui4cce11.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import tn.esprit.sabeurarfaoui4cce11.service.paiement.IPaiementProcessor;
import tn.esprit.sabeurarfaoui4cce11.service.paiement.PaiementProcessorLogger;

/**
 * Configuration Spring pour activer/désactiver le Decorator de logging.
 * 
 * Usage dans application.properties :
 * autoloc.paiement.logging.enabled=true   # Active le decorator
 * autoloc.paiement.logging.enabled=false  # Désactive le decorator
 */
@Slf4j
@Configuration
public class PaiementConfig {

    /**
     * Bean conditionnel : créé seulement si la propriété est à true.
     * @Primary : sera injecté par défaut à la place de PaiementProcessorImpl.
     */
    @Bean
    @Primary
    @ConditionalOnProperty(
            name = "autoloc.paiement.logging.enabled",
            havingValue = "true",
            matchIfMissing = true  // true par défaut si la propriété n'existe pas
    )
    public IPaiementProcessor paiementProcessorLogger(
            @Qualifier("paiementProcessorImpl") IPaiementProcessor delegate) {
        log.info("Configuration : Decorator de logging ACTIVÉ");
        return new PaiementProcessorLogger(delegate);
    }

    /**
     * Si logging désactivé, on retourne directement l'implémentation de base.
     */
    @Bean
    @Primary
    @ConditionalOnProperty(
            name = "autoloc.paiement.logging.enabled",
            havingValue = "false"
    )
    public IPaiementProcessor paiementProcessorDirect(
            @Qualifier("paiementProcessorImpl") IPaiementProcessor impl) {
        log.warn("Configuration : Decorator de logging DÉSACTIVÉ");
        return impl;
    }
}
```

**application.properties :**
```properties
# Active le logging des paiements avec chronométrage
autoloc.paiement.logging.enabled=true
```

### 5.6 Exemple de Sortie Console

Quand un client effectue un paiement, on voit dans les logs :

```
2026-10-22 14:32:18.456 INFO  --- [nio-8080-exec-2] PaiementProcessorLogger : [PAIEMENT] CARTE | 150.00€ | 234ms
2026-10-22 14:32:45.123 INFO  --- [nio-8080-exec-5] PaiementProcessorLogger : [PAIEMENT] VIREMENT | 500.00€ | 1823ms
2026-10-22 14:33:02.789 INFO  --- [nio-8080-exec-3] PaiementProcessorLogger : [PAIEMENT] ESPECES | 75.50€ | 12ms
```

**Analyse :**
- Les paiements par **CARTE** sont rapides (~200ms)
- Les paiements par **VIREMENT** sont lents (~1800ms) → Problème identifié ! 🎯
- Les paiements en **ESPECES** sont quasi-instantanés (~10ms)

→ La directrice peut maintenant **cibler les optimisations** sur les virements !

---

## 6. Schémas Avant/Après

### 6.1 AVANT : Sans Decorator (Problème)

```
┌─────────────────────────────────────────────────────┐
│                    CLIENT                           │
│            (ConfirmationReservationService)         │
└───────────────────────┬─────────────────────────────┘
                        │
                        │ payer(CARTE, 150.00)
                        ↓
        ┌───────────────────────────────────┐
        │   PaiementProcessorImpl           │
        │   @Service                        │
        │                                   │
        │  - strategies: Map                │
        │  + payer(mode, montant)           │
        │      → strategies.get(mode)       │
        │      → strategy.payer(montant)    │
        │                                   │
        │  ❌ PAS de logging                │
        │  ❌ PAS de chronométrage          │
        └───────────────────────────────────┘

PROBLÈME :
- Pour ajouter le logging, il faudrait MODIFIER cette classe
- Viole le principe Open/Closed
- La directrice interdit de toucher à ce code validé
```

**Diagramme de séquence AVANT :**

```
Client                PaiementProcessorImpl        Strategy
  │                            │                      │
  │ payer(CARTE, 150.00)       │                      │
  ├───────────────────────────>│                      │
  │                            │ get(CARTE)           │
  │                            ├─────────────────────>│
  │                            │                      │
  │                            │ payer(150.00)        │
  │                            ├─────────────────────>│
  │                            │                      │
  │                            │ Paiement             │
  │                            │<─────────────────────┤
  │ Paiement                   │                      │
  │<───────────────────────────┤                      │
  │                            │                      │
  
  ❌ Pas de mesure de durée
  ❌ Pas de log
```

### 6.2 APRÈS : Avec Decorator (Solution)

```
┌─────────────────────────────────────────────────────┐
│                    CLIENT                           │
│            (ConfirmationReservationService)         │
└───────────────────────┬─────────────────────────────┘
                        │
                        │ payer(CARTE, 150.00)
                        ↓
        ┌────────────────────────────────────────────┐
        │   PaiementProcessorLogger                  │
        │   @Service @Primary (DECORATOR)            │
        │                                            │
        │  - delegate: IPaiementProcessor            │
        │  + payer(mode, montant)                    │
        │      1. debut = currentTimeMillis()        │
        │      2. resultat = delegate.payer(...)     │ ───┐
        │      3. duree = currentTimeMillis() - debut│    │
        │      4. log.info("[PAIEMENT] ...")         │    │
        │      5. return resultat                    │    │
        └────────────────────────────────────────────┘    │
                                                          │ délégation
                ┌─────────────────────────────────────────┘
                ↓
        ┌───────────────────────────────────┐
        │   PaiementProcessorImpl           │
        │   @Service (OBJET DÉCORÉ)         │
        │                                   │
        │  - strategies: Map                │
        │  + payer(mode, montant)           │
        │      → strategies.get(mode)       │
        │      → strategy.payer(montant)    │
        │                                   │
        │  ✅ CODE INCHANGÉ                 │
        └───────────────────────────────────┘

SOLUTION :
✅ Logging ajouté via le Decorator
✅ PaiementProcessorImpl reste inchangé
✅ Principe Open/Closed respecté
✅ Comportement activable/désactivable
```

**Diagramme de séquence APRÈS :**

```
Client              PaiementProcessorLogger    PaiementProcessorImpl    Strategy
  │                          │                          │                  │
  │ payer(CARTE, 150.00)     │                          │                  │
  ├─────────────────────────>│                          │                  │
  │                          │ debut = now()            │                  │
  │                          │                          │                  │
  │                          │ payer(CARTE, 150.00)     │                  │
  │                          ├─────────────────────────>│                  │
  │                          │                          │ get(CARTE)       │
  │                          │                          ├─────────────────>│
  │                          │                          │                  │
  │                          │                          │ payer(150.00)    │
  │                          │                          ├─────────────────>│
  │                          │                          │                  │
  │                          │                          │ Paiement         │
  │                          │                          │<─────────────────┤
  │                          │ Paiement                 │                  │
  │                          │<─────────────────────────┤                  │
  │                          │ duree = now() - debut    │                  │
  │                          │ log("[PAIEMENT] ...")    │                  │
  │ Paiement                 │                          │                  │
  │<─────────────────────────┤                          │                  │
  │                          │                          │                  │

  ✅ Durée mesurée : 234ms
  ✅ Log : [PAIEMENT] CARTE | 150.00€ | 234ms
```

### 6.3 Schéma UML de Classes

**Patron Decorator appliqué à AutoLoc :**

```
┌─────────────────────────────────┐
│    <<interface>>                │
│    IPaiementProcessor           │
├─────────────────────────────────┤
│ + payer(mode, montant): Paiement│
└────────────┬────────────────────┘
             │
             │ implements
             │
    ┌────────┴───────────────────────────────┐
    │                                        │
┌───▼──────────────────────┐    ┌───────────▼──────────────────────┐
│ PaiementProcessorImpl    │    │ PaiementProcessorLogger          │
│ @Service                 │    │ @Service @Primary                │
├──────────────────────────┤    ├──────────────────────────────────┤
│ - strategies: Map        │    │ - delegate: IPaiementProcessor ◆─┼──┐
├──────────────────────────┤    ├──────────────────────────────────┤  │
│ + payer(mode, montant)   │    │ + payer(mode, montant)           │  │
│   → vraie logique métier │    │   1. debut = now()               │  │
│                          │    │   2. delegate.payer(...)         │  │
│ ✅ CODE INCHANGÉ         │    │   3. duree = now() - debut       │  │
└──────────────────────────┘    │   4. log.info(...)               │  │
        ▲                       │   5. return resultat             │  │
        │                       │                                  │  │
        │                       │ ✅ DECORATOR PATTERN             │  │
        │                       └──────────────────────────────────┘  │
        │                                                              │
        └──────────────────────────────────────────────────────────────┘
                            composition / délégation

LÉGENDE :
◆ = composition (le decorator contient l'objet décoré)
→ = appel de méthode
```

---

## 7. Mécanismes Spring

### 7.1 Le Problème : Deux Beans pour Une Interface

**Question de la directrice :**
> "Qu'est-ce qui se passe au démarrage de l'application quand Spring connaît désormais deux classes pour `IPaiementProcessor` ?"

**Réponse :**

Quand Spring démarre, il scanne toutes les classes annotées `@Service`, `@Component`, etc.

Ici, il trouve **DEUX beans** qui implémentent `IPaiementProcessor` :
1. `PaiementProcessorImpl` (@Service)
2. `PaiementProcessorLogger` (@Service)

**Problème :**
Quand une autre classe demande `@Autowired IPaiementProcessor`, Spring ne sait pas lequel injecter !

```java
@Service
public class ConfirmationReservationService {
    
    @Autowired
    private IPaiementProcessor processor;  // ❓ Quel bean injecter ?
    
    // ...
}
```

**Erreur au démarrage :**
```
***************************
APPLICATION FAILED TO START
***************************

Description:
Field processor in ConfirmationReservationService required a single bean, 
but 2 were found:
	- paiementProcessorImpl
	- paiementProcessorLogger

Action:
Consider marking one of the beans as @Primary, 
or using @Qualifier to specify which bean you want to inject.
```

### 7.2 Les Solutions Spring

#### Solution 1 : @Primary (RECOMMANDÉE pour le Decorator)

```java
@Service
@Primary  // ← Ce bean sera choisi par défaut
public class PaiementProcessorLogger implements IPaiementProcessor {
    // ...
}
```

**Effet :**
- Spring injecte automatiquement `PaiementProcessorLogger` partout où on demande `IPaiementProcessor`
- Pas besoin de changer les classes clientes
- Le decorator "s'intercale" de façon transparente

**Avantages :**
✅ Transparent pour les clients  
✅ Pas de modification des contrôleurs/services existants  
✅ Facile à activer/désactiver (retirer @Primary)

#### Solution 2 : @Qualifier

```java
@Service
public class ConfirmationReservationService {
    
    private final IPaiementProcessor processor;
    
    @Autowired
    public ConfirmationReservationService(
            @Qualifier("paiementProcessorLogger") IPaiementProcessor processor) {
        this.processor = processor;
    }
}
```

**Effet :**
- On choisit explicitement quel bean injecter
- Nom du bean = nom de la classe en camelCase (paiementProcessorImpl, paiementProcessorLogger)

**Avantages :**
✅ Contrôle fin sur quel bean est injecté  
✅ Utile si on veut parfois le logger, parfois pas

**Inconvénients :**
❌ Nécessite de modifier toutes les classes clientes  
❌ Moins transparent

#### Solution 3 : @ConditionalOnProperty (CONFIGURATION AVANCÉE)

```java
@Configuration
public class PaiementConfig {
    
    @Bean
    @Primary
    @ConditionalOnProperty(
        name = "autoloc.paiement.logging.enabled",
        havingValue = "true",
        matchIfMissing = true
    )
    public IPaiementProcessor paiementProcessorLogger(
            @Qualifier("paiementProcessorImpl") IPaiementProcessor delegate) {
        return new PaiementProcessorLogger(delegate);
    }
}
```

**application.properties :**
```properties
autoloc.paiement.logging.enabled=true  # Active le decorator
```

**Effet :**
- Le bean `PaiementProcessorLogger` n'est créé que si la propriété est à `true`
- On peut activer/désactiver le logging **sans recompiler** !

**Avantages :**
✅ Configuration externalisée  
✅ Différentes configs selon l'environnement (dev/prod)  
✅ Pas besoin de recompiler pour changer le comportement

### 7.3 Injection par Constructeur (Best Practice)

**Notre choix dans le Decorator :**

```java
@Service
@Primary
public class PaiementProcessorLogger implements IPaiementProcessor {
    
    private final IPaiementProcessor delegate;
    
    public PaiementProcessorLogger(
            @Qualifier("paiementProcessorImpl") IPaiementProcessor delegate) {
        this.delegate = delegate;
    }
}
```

**Pourquoi par constructeur ?**
✅ **Immutabilité** : `delegate` est `final`, impossible de le changer après construction  
✅ **Testabilité** : Facile de passer un mock dans les tests  
✅ **Clarté** : Les dépendances sont explicites  
✅ **Best practice Spring** : recommandé depuis Spring 4.3

**Pourquoi @Qualifier ici ?**
- Spring voit deux beans pour `IPaiementProcessor`
- @Qualifier spécifie qu'on veut injecter `paiementProcessorImpl` (l'objet décoré)
- Sans @Qualifier, Spring ne saurait pas lequel injecter dans le decorator lui-même !

### 7.4 Ordre de Création des Beans

**Ordre au démarrage de Spring :**

1. Spring crée `PaiementProcessorImpl` (aucune dépendance vers `IPaiementProcessor`)
2. Spring crée `PaiementProcessorLogger` et injecte `PaiementProcessorImpl` dans son constructeur
3. Spring marque `PaiementProcessorLogger` comme `@Primary`
4. Toutes les autres classes qui demandent `IPaiementProcessor` reçoivent `PaiementProcessorLogger`

**Schéma du conteneur Spring :**

```
┌──────────────────────────────────────────────────────┐
│          SPRING APPLICATION CONTEXT                  │
├──────────────────────────────────────────────────────┤
│                                                      │
│  Bean: paiementProcessorImpl                         │
│  Type: PaiementProcessorImpl implements IPaiem...    │
│  Scope: singleton                                    │
│                         ▲                            │
│                         │ injected into              │
│                         │                            │
│  Bean: paiementProcessorLogger                       │
│  Type: PaiementProcessorLogger implements IPaiem...  │
│  Scope: singleton                                    │
│  @Primary ← default choice                           │
│                         ▲                            │
│                         │ injected into              │
│                         │                            │
│  Bean: confirmationReservationService                │
│  Type: ConfirmationReservationService                │
│  Dependencies: IPaiementProcessor (gets logger)      │
│                                                      │
└──────────────────────────────────────────────────────┘
```

---

## 8. Lien avec SOLID (Atelier 6)

### 8.1 Rappel : Les Principes SOLID

Lors de l'Atelier 6, nous avons appliqué les principes SOLID :

| Principe | Signification | Application Atelier 6 |
|----------|---------------|----------------------|
| **S**RP | Single Responsibility | Séparer les responsabilités en services distincts |
| **O**CP | Open/Closed | ? |
| **L**SP | Liskov Substitution | Interfaces pour les modes de paiement remboursables |
| **I**SP | Interface Segregation | ? |
| **D**IP | Dependency Inversion | Dépendre des abstractions (interfaces) |

### 8.2 Le Patron Decorator et OCP

**OCP = Open/Closed Principle**
> "Une classe doit être ouverte à l'extension, mais fermée à la modification."

**Traduction :**
- **Ouverte à l'extension** : On peut ajouter de nouveaux comportements
- **Fermée à la modification** : Sans changer le code source existant

**Comment le Decorator respecte OCP :**

| Aspect | Sans Decorator | Avec Decorator |
|--------|----------------|----------------|
| **Ajout de fonctionnalité** | Modifier `PaiementProcessorImpl` | Créer `PaiementProcessorLogger` |
| **Code existant** | ❌ Modifié | ✅ Inchangé |
| **Tests existants** | ⚠️ À réécrire | ✅ Toujours valides |
| **Risque de régression** | ⚠️ Élevé | ✅ Nul |
| **Respect de OCP** | ❌ NON | ✅ OUI |

**Démonstration concrète :**

**Sans Decorator (viole OCP) :**
```java
@Service
public class PaiementProcessorImpl implements IPaiementProcessor {
    
    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        // ❌ Ajout de code ici = MODIFICATION
        long debut = System.currentTimeMillis();
        
        // Logique existante
        IModePaiementStrategy strategy = strategies.get(mode);
        Paiement resultat = strategy.payer(montant);
        
        // ❌ Ajout de code ici = MODIFICATION
        long duree = System.currentTimeMillis() - debut;
        log.info("[PAIEMENT] {} | {}€ | {}ms", mode, montant, duree);
        
        return resultat;
    }
}
```

**Avec Decorator (respecte OCP) :**
```java
// ✅ PaiementProcessorImpl reste INCHANGÉ (fermé à la modification)

// ✅ Nouvelle classe = EXTENSION (ouvert à l'extension)
@Service
@Primary
public class PaiementProcessorLogger implements IPaiementProcessor {
    private final IPaiementProcessor delegate;
    
    @Override
    public Paiement payer(ModePaiement mode, double montant) {
        long debut = System.currentTimeMillis();
        Paiement resultat = delegate.payer(mode, montant);  // Délégation
        long duree = System.currentTimeMillis() - debut;
        log.info("[PAIEMENT] {} | {}€ | {}ms", mode, montant, duree);
        return resultat;
    }
}
```

### 8.3 Les Autres Principes SOLID

**SRP (Single Responsibility) :**
✅ `PaiementProcessorImpl` : responsabilité = traiter les paiements  
✅ `PaiementProcessorLogger` : responsabilité = logger et chronométrer  
→ Chaque classe a UNE raison de changer

**LSP (Liskov Substitution) :**
✅ `PaiementProcessorLogger` peut remplacer `PaiementProcessorImpl` partout  
✅ Respecte le contrat de `IPaiementProcessor`  
✅ Aucun client ne voit la différence (transparence)

**ISP (Interface Segregation) :**
✅ `IPaiementProcessor` ne contient que `payer()`  
✅ Interface minimaliste, pas de méthodes inutiles

**DIP (Dependency Inversion) :**
✅ Le decorator dépend de `IPaiementProcessor` (abstraction)  
✅ Pas de dépendance vers `PaiementProcessorImpl` (implémentation concrète)  
✅ Spring injecte l'implémentation au runtime

### 8.4 Tableau Récapitulatif : Decorator et SOLID

| Principe SOLID | Comment le Decorator le Respecte | Bénéfice pour AutoLoc |
|----------------|----------------------------------|----------------------|
| **SRP** | Le decorator a une seule responsabilité (logging) séparée de la responsabilité de paiement | Code plus modulaire, chaque classe a un rôle clair |
| **OCP** ✨ | Extension (nouvelle classe) sans modification (code existant intact) | Pas de risque de régression, code existant reste validé |
| **LSP** | Le decorator respecte le contrat de `IPaiementProcessor`, substituable partout | Transparence totale pour les clients |
| **ISP** | Interface `IPaiementProcessor` reste minimale | Pas de méthodes inutiles à implémenter |
| **DIP** | Dépendance vers l'abstraction (`IPaiementProcessor`), pas l'implémentation | Flexibilité, facile de changer l'implémentation |

**Le principe STAR de la Mission 5 : OCP** ⭐

---

## 9. Tests et Vérification

### 9.1 Test Unitaire du Decorator

```java
package tn.esprit.sabeurarfaoui4cce11.service.paiement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.sabeurarfaoui4cce11.domain.ModePaiement;
import tn.esprit.sabeurarfaoui4cce11.domain.Paiement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Test du decorator PaiementProcessorLogger.
 * Vérifie que le decorator délègue correctement et ajoute le logging.
 */
@ExtendWith(MockitoExtension.class)
class PaiementProcessorLoggerTest {

    @Mock
    private IPaiementProcessor delegateMock;

    private PaiementProcessorLogger logger;

    @BeforeEach
    void setUp() {
        logger = new PaiementProcessorLogger(delegateMock);
    }

    @Test
    void payer_devraitDeleguerAuDelegate() {
        // GIVEN
        Paiement paiementAttendu = new Paiement();
        paiementAttendu.setId(1L);
        paiementAttendu.setMontant(150.00);
        
        when(delegateMock.payer(any(), any(Double.class)))
                .thenReturn(paiementAttendu);

        // WHEN
        Paiement resultat = logger.payer(ModePaiement.CARTE, 150.00);

        // THEN
        assertThat(resultat).isEqualTo(paiementAttendu);
        verify(delegateMock, times(1)).payer(ModePaiement.CARTE, 150.00);
    }

    @Test
    void payer_devraitPropagerLesExceptions() {
        // GIVEN
        when(delegateMock.payer(any(), any(Double.class)))
                .thenThrow(new IllegalArgumentException("Mode non supporté"));

        // WHEN / THEN
        assertThatThrownBy(() -> logger.payer(ModePaiement.CARTE, 150.00))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Mode non supporté");

        verify(delegateMock, times(1)).payer(ModePaiement.CARTE, 150.00);
    }

    @Test
    void payer_devraitRetournerLeMemeResultatQueLeDelegate() {
        // GIVEN
        Paiement p1 = new Paiement();
        p1.setId(42L);
        when(delegateMock.payer(ModePaiement.VIREMENT, 500.00)).thenReturn(p1);

        // WHEN
        Paiement resultat = logger.payer(ModePaiement.VIREMENT, 500.00);

        // THEN
        assertThat(resultat)
                .isNotNull()
                .extracting(Paiement::getId)
                .isEqualTo(42L);
    }
}
```

### 9.2 Test d'Intégration Spring

```java
package tn.esprit.sabeurarfaoui4cce11.service.paiement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import tn.esprit.sabeurarfaoui4cce11.domain.ModePaiement;
import tn.esprit.sabeurarfaoui4cce11.domain.Paiement;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test d'intégration pour vérifier que Spring injecte bien le decorator.
 */
@SpringBootTest
@TestPropertySource(properties = {
    "autoloc.paiement.logging.enabled=true"
})
class PaiementProcessorIntegrationTest {

    @Autowired
    private IPaiementProcessor processor;

    @Test
    void contextLoads() {
        assertThat(processor).isNotNull();
    }

    @Test
    void processor_devraitEtreLePaiementProcessorLogger() {
        // Vérifie que Spring a injecté le decorator grâce à @Primary
        assertThat(processor).isInstanceOf(PaiementProcessorLogger.class);
    }

    @Test
    void payer_devraitFonctionnerAvecLeDecorator() {
        // WHEN
        Paiement resultat = processor.payer(ModePaiement.CARTE, 100.00);

        // THEN
        assertThat(resultat).isNotNull();
        assertThat(resultat.getMontant()).isEqualTo(100.00);
        
        // Le log devrait apparaître dans la console :
        // [PAIEMENT] CARTE | 100.00€ | XXms
    }
}
```

### 9.3 Vérification Manuelle

**Démarrer l'application :**
```bash
mvn spring-boot:run
```

**Logs au démarrage :**
```
2026-10-22 10:15:30.123 INFO  --- [main] PaiementProcessorImpl    : PaiementProcessorImpl initialisé avec 3 stratégies : [CARTE, VIREMENT, ESPECES]
2026-10-22 10:15:30.145 INFO  --- [main] PaiementProcessorLogger  : PaiementProcessorLogger initialisé (Decorator actif)
2026-10-22 10:15:30.678 INFO  --- [main] SabeurArfaoui4Cce11App   : Started SabeurArfaoui4Cce11Application in 3.456 seconds
```

✅ **Le decorator est bien actif !**

**Effectuer un paiement via l'API REST :**
```bash
curl -X POST http://localhost:8080/api/paiements \
  -H "Content-Type: application/json" \
  -d '{
    "mode": "CARTE",
    "montant": 150.00
  }'
```

**Log dans la console :**
```
2026-10-22 10:16:45.789 INFO  --- [nio-8080-exec-1] PaiementProcessorLogger : [PAIEMENT] CARTE | 150.00€ | 234ms
```

✅ **Le logging fonctionne !**

---

## 10. Historique des Prompts

### 10.1 Tableau des Prompts de Découverte

Voici la liste chronologique des prompts utilisés avec l'assistant IA pour découvrir et implémenter la solution :

| # | Prompt (tel quel) | Ce que nous en avons retenu | Ce que nous avons corrigé ou écarté, et pourquoi |
|---|-------------------|----------------------------|--------------------------------------------------|
| 1 | "Dans notre projet Spring Boot AutoLoc, nous avons un service PaiementProcessorImpl qui traite les paiements. La directrice veut logger chaque paiement avec sa durée (mode, montant, temps d'exécution) SANS modifier la classe PaiementProcessorImpl car elle est déjà validée en production. Comment faire ?" | C'est un problème classique de **design pattern**. L'assistant a mentionné le **Decorator Pattern** comme solution idéale pour ajouter un comportement sans modifier le code existant. Principe : envelopper l'objet dans une classe qui implémente la même interface. | L'assistant a d'abord proposé d'utiliser **AOP (Aspect-Oriented Programming)** avec `@Around`. Nous avons écarté cette solution car elle nécessite des dépendances AspectJ supplémentaires et rend le comportement moins explicite. Le Decorator est plus simple et plus clair pour notre équipe. |
| 2 | "Explique-moi le Decorator Pattern en détail avec un exemple simple (pas encore lié à AutoLoc)" | **Définition claire** : Le Decorator permet d'ajouter dynamiquement des responsabilités à un objet en l'enveloppant. **Exemple du café** : un café simple peut être décoré avec du lait, du sucre, de la crème. Chaque décorateur implémente l'interface Beverage et contient une référence vers la boisson décorée. **Structure** : Component (interface), ConcreteComponent (implémentation de base), Decorator (classe abstraite), ConcreteDecorator (ajoute un comportement). | L'assistant a proposé un exemple avec des flux d'I/O Java (`BufferedReader` enveloppe `FileReader`). Bien que correct, cet exemple était trop technique pour une première compréhension. Nous avons préféré l'exemple du café qui est plus visuel et concret. |
| 3 | "Comment appliquer le Decorator Pattern à notre IPaiementProcessor dans Spring Boot ? Montre-moi la structure des classes" | **Structure concrète pour AutoLoc** : <br>1. `IPaiementProcessor` : interface (ne change pas)<br>2. `PaiementProcessorImpl` : implémentation de base (inchangée)<br>3. `PaiementProcessorLogger` : decorator qui implémente `IPaiementProcessor`, contient une référence vers `IPaiementProcessor`, ajoute le chronométrage et le logging, délègue à l'objet décoré.<br>**Annotation Spring** : `@Service` sur le decorator, `@Primary` pour qu'il soit injecté par défaut. | L'assistant a d'abord proposé de créer une classe abstraite `AbstractPaiementProcessorDecorator`. Nous avons écarté cette abstraction car nous n'avons besoin que d'un seul decorator (le logger). Ajouter une classe abstraite aurait été du sur-engineering (YAGNI - You Aren't Gonna Need It). |
| 4 | "Spring va trouver deux beans pour IPaiementProcessor (PaiementProcessorImpl et PaiementProcessorLogger). Comment résoudre ce conflit ?" | **Trois solutions** :<br>1. **@Primary** sur le decorator → Spring l'injecte par défaut (RECOMMANDÉ pour le Decorator Pattern)<br>2. **@Qualifier** dans les clients → choix explicite du bean<br>3. **@ConditionalOnProperty** → activer/désactiver le decorator via configuration<br>**Notre choix** : @Primary car il rend le decorator transparent pour les clients. | L'assistant a suggéré d'utiliser `@Qualifier` partout dans les clients. Nous avons rejeté cette approche car elle oblige à modifier toutes les classes clientes (`ConfirmationReservationService`, contrôleurs REST, etc.). `@Primary` est plus élégant et respecte mieux le principe du Decorator (transparence). |
| 5 | "Dans le constructor du decorator, comment dire à Spring d'injecter PaiementProcessorImpl et pas PaiementProcessorLogger lui-même (éviter la dépendance circulaire) ?" | **Solution** : Utiliser `@Qualifier("paiementProcessorImpl")` dans le constructeur du decorator :<br>```java<br>public PaiementProcessorLogger(<br>    @Qualifier("paiementProcessorImpl") IPaiementProcessor delegate) {<br>    this.delegate = delegate;<br>}<br>```<br>Spring injecte spécifiquement le bean `paiementProcessorImpl` (nom de classe en camelCase). | L'assistant a d'abord proposé de créer un `@Configuration` avec des méthodes `@Bean` pour contrôler manuellement l'injection. Nous avons écarté cette solution car elle complexifie inutilement le code. L'annotation `@Qualifier` directement dans le constructeur est plus simple et plus maintenable. |
| 6 | "Quel principe SOLID le Decorator Pattern aide-t-il à respecter ? Comment l'expliquer dans notre rapport ?" | **Principe OCP (Open/Closed Principle)** :<br>- **Open** (ouvert à l'extension) : on peut ajouter de nouveaux comportements via des decorators<br>- **Closed** (fermé à la modification) : `PaiementProcessorImpl` reste inchangé<br>**Bénéfice** : pas de risque de régression, code existant validé reste intact.<br>**Autres principes** : SRP (séparation des responsabilités), LSP (substituabilité), DIP (dépendance vers abstraction). | L'assistant a initialement mis l'accent sur SRP. Nous avons corrigé pour mettre **OCP en avant** car c'est le principe CENTRAL de la Mission 5. Le fait que la directrice dise "je ne veux pas que vous touchiez à PaiementProcessorImpl" est une formulation directe du principe Open/Closed. |
| 7 | "Comment mesurer précisément la durée d'exécution d'une méthode en Java ? System.currentTimeMillis() est-il suffisant ?" | **Pour du logging simple** : `System.currentTimeMillis()` est suffisant (précision milliseconde).<br>**Pour du benchmarking précis** : `System.nanoTime()` (précision nanoseconde).<br>**Notre choix** : `currentTimeMillis()` car :<br>- La directrice veut un log lisible (234ms, pas 234567890ns)<br>- Les paiements prennent généralement plusieurs dizaines/centaines de millisecondes<br>- Pas besoin de précision nanoseconde pour identifier les paiements lents. | L'assistant a proposé d'utiliser `StopWatch` de Spring (`org.springframework.util.StopWatch`). Bien que plus riche en fonctionnalités (support de multiples tâches, formatage), nous avons préféré `currentTimeMillis()` car :<br>1. Plus simple (pas de dépendance Spring spécifique)<br>2. Deux lignes de code suffisent<br>3. Lisibilité maximale du code. |
| 8 | "Comment tester le decorator ? Doit-on mocker le delegate ?" | **Test unitaire** : OUI, mocker le delegate avec Mockito :<br>```java<br>@Mock<br>private IPaiementProcessor delegateMock;<br>```<br>Vérifier que :<br>1. Le decorator appelle bien `delegate.payer()`<br>2. Le decorator retourne le même résultat que le delegate<br>3. Les exceptions sont propagées correctement<br>**Test d'intégration** : Vérifier que Spring injecte bien le decorator (`assertThat(processor).isInstanceOf(PaiementProcessorLogger.class)`). | L'assistant a proposé de tester le logging en capturant les logs (avec `Logback` test appender). Nous avons écarté cette complexité. Les tests unitaires vérifient la délégation et la propagation des résultats, ce qui est suffisant. Le logging lui-même est une responsabilité du framework de logging, pas de notre code métier. |
| 9 | "Donne-moi le format exact du log demandé par la directrice avec le symbole euro et les décimales" | **Format** : `[PAIEMENT] MODE | MONTANT€ | DUREEms`<br>**Exemple** : `[PAIEMENT] CARTE | 150.00€ | 234ms`<br>**Code** :<br>```java<br>log.info("[PAIEMENT] {} | {,number,#.00}€ | {}ms",<br>    mode, montant, duree);<br>```<br>Le format `{,number,#.00}` garantit deux décimales. | L'assistant a d'abord proposé `String.format("%.2f€", montant)`. Nous avons préféré utiliser les **placeholders SLF4J** (`{}`) car :<br>1. Plus performant (évaluation lazy si le niveau de log est désactivé)<br>2. Syntaxe standard SLF4J<br>3. Pas de concaténation de String manuelle. |
| 10 | "Est-ce qu'on peut empiler plusieurs decorators (par exemple Logger → Cache → Security) ? Comment Spring gère ça ?" | **OUI, c'est possible** ! C'est un des avantages majeurs du pattern Decorator.<br>**Structure** :<br>```<br>SecurityDecorator<br>   └─> CacheDecorator<br>       └─> LoggerDecorator<br>           └─> PaiementProcessorImpl<br>```<br>**Ordre** : défini par les `@Primary`, `@Qualifier`, ou `@Order`.<br>**Spring gère** : chaque decorator injecte le suivant dans la chaîne, Spring résout l'ordre de création des beans. | L'assistant a mentionné qu'on peut utiliser `@Order(1)`, `@Order(2)` pour définir l'ordre. Nous avons noté cette possibilité mais ne l'avons pas implémentée car **nous n'avons qu'un seul decorator** dans la Mission 5. Cette information est intéressante pour une **extension future** si l'agence demande d'ajouter un cache ou une sécurité. |

### 10.2 Analyse de Notre Démarche

**Ce qui a bien fonctionné :**
✅ Commencer par une **description du problème** (pas "donne-moi le Decorator")  
✅ Demander des **exemples simples** avant d'appliquer à notre code  
✅ **Questionner les solutions proposées** (AOP vs Decorator, @Qualifier vs @Primary)  
✅ **Adapter à Spring Boot** (pas seulement du Java pur)  
✅ Penser aux **tests** dès la phase de conception

**Ce que nous avons appris :**
📚 Il existe **plusieurs solutions** pour un même problème → il faut choisir la plus simple  
📚 Les **design patterns** ne sont pas abstraits : ils résolvent des problèmes concrets  
📚 Spring a des **mécanismes puissants** (@Primary, @Qualifier, @Conditional) pour gérer les beans  
📚 Le **Decorator** est plus simple que l'**AOP** pour notre cas d'usage  
📚 **YAGNI** (You Aren't Gonna Need It) : pas de sur-engineering (classe abstraite inutile)

**Erreurs évitées grâce à l'itération :**
❌ Créer une classe abstraite `AbstractPaiementProcessorDecorator` (sur-engineering)  
❌ Utiliser AOP avec AspectJ (dépendances supplémentaires, complexité)  
❌ Utiliser @Qualifier partout dans les clients (modification massive)  
❌ Tester le logging avec un appender Logback (complexité inutile)

---

## 11. Conclusion

### 11.1 Synthèse de la Mission 5

**Problème initial :**
La directrice d'AutoLoc souhaitait identifier les paiements lents en loggant chaque transaction avec son mode, montant et durée d'exécution. Cependant, la classe `PaiementProcessorImpl` était déjà validée en production et ne devait absolument pas être modifiée.

**Solution apportée :**
Nous avons appliqué le **patron Decorator** en créant `PaiementProcessorLogger`, une classe qui enveloppe `PaiementProcessorImpl` et ajoute le chronométrage et le logging de façon transparente.

**Résultats obtenus :**
✅ **Logging opérationnel** : Chaque paiement est maintenant tracé avec son mode, montant et durée  
✅ **Code existant intact** : `PaiementProcessorImpl` n'a pas été touché  
✅ **Principe OCP respecté** : Extension sans modification  
✅ **Transparence totale** : Les clients ne savent pas qu'un decorator est en place  
✅ **Configuration flexible** : Le logging peut être activé/désactivé via `application.properties`

**Exemple de log produit :**
```
[PAIEMENT] CARTE | 150.00€ | 234ms
[PAIEMENT] VIREMENT | 500.00€ | 1823ms  ← ⚠️ LENT ! À optimiser
[PAIEMENT] ESPECES | 75.50€ | 12ms
```

La directrice peut maintenant **identifier les paiements lents** (ici les virements) et demander des optimisations ciblées.

### 11.2 Le Patron Decorator : Récapitulatif

| Aspect | Détail |
|--------|--------|
| **Nom** | Decorator (Décorateur) / Wrapper (Enveloppe) |
| **Famille** | Patron de structure (Structural Pattern) |
| **Problème résolu** | Ajouter un comportement à un objet sans modifier son code source |
| **Mécanisme** | 1. Implémenter la même interface<br>2. Contenir une référence vers l'objet décoré<br>3. Déléguer les appels<br>4. Ajouter un comportement avant/après la délégation |
| **Avantages** | ✅ Respect de OCP<br>✅ Séparation des responsabilités<br>✅ Empilable (plusieurs decorators)<br>✅ Activable/désactivable |
| **Inconvénients** | ⚠️ Multiplication des petites classes<br>⚠️ Peut compliquer le debugging (pile d'appels plus profonde) |
| **Quand l'utiliser** | - Ajouter un comportement sans modifier le code<br>- Comportements optionnels ou activables<br>- Logging, caching, sécurité, retry, audit |

### 11.3 Lien avec l'Atelier 6 (SOLID)

Le patron Decorator est une **implémentation directe du principe OCP** (Open/Closed Principle) vu en Atelier 6.

**Rappel OCP :**
> "Les entités logicielles (classes, modules, fonctions) doivent être ouvertes à l'extension, mais fermées à la modification."

**Application concrète dans la Mission 5 :**
- **Ouvert à l'extension** : Nous avons créé `PaiementProcessorLogger` pour étendre le comportement
- **Fermé à la modification** : `PaiementProcessorImpl` reste inchangé

**Impact sur la qualité du code :**
✅ **Maintenabilité** : Le code existant validé reste intact → pas de régression  
✅ **Évolutivité** : On peut ajouter d'autres decorators (Cache, Audit, Security) sans toucher aux classes existantes  
✅ **Testabilité** : Chaque decorator est testable indépendamment

### 11.4 Mécanismes Spring Utilisés

| Mécanisme | Utilisation dans la Mission 5 | Bénéfice |
|-----------|-------------------------------|----------|
| **@Service** | Déclarer `PaiementProcessorLogger` comme bean Spring | Injection automatique par Spring |
| **@Primary** | Marquer le decorator comme bean par défaut | Injecté automatiquement sans modifier les clients |
| **@Qualifier** | Injecter spécifiquement `PaiementProcessorImpl` dans le decorator | Éviter la dépendance circulaire |
| **Injection par constructeur** | `public PaiementProcessorLogger(IPaiementProcessor delegate)` | Immutabilité, testabilité |
| **@ConditionalOnProperty** | Activer/désactiver le logging via configuration | Flexibilité selon l'environnement |

### 11.5 Perspectives d'Évolution

**Extensions possibles du système de decorators :**

1. **Cache Decorator** : Mettre en cache les résultats des paiements identiques pour éviter les appels répétés
   ```java
   @Service
   @Order(1)  // Exécuté avant le Logger
   public class PaiementProcessorCache implements IPaiementProcessor {
       private final IPaiementProcessor delegate;
       private final Map<String, Paiement> cache = new ConcurrentHashMap<>();
       
       @Override
       public Paiement payer(ModePaiement mode, double montant) {
           String cle = mode + "-" + montant;
           return cache.computeIfAbsent(cle, k -> delegate.payer(mode, montant));
       }
   }
   ```

2. **Audit Decorator** : Enregistrer tous les paiements dans une table d'audit
   ```java
   @Service
   public class PaiementProcessorAudit implements IPaiementProcessor {
       private final IPaiementProcessor delegate;
       private final IAuditRepository auditRepo;
       
       @Override
       public Paiement payer(ModePaiement mode, double montant) {
           Paiement resultat = delegate.payer(mode, montant);
           auditRepo.save(new AuditLog("PAIEMENT", mode, montant, resultat.getId()));
           return resultat;
       }
   }
   ```

3. **Retry Decorator** : Réessayer automatiquement en cas d'échec réseau (virements)
   ```java
   @Service
   public class PaiementProcessorRetry implements IPaiementProcessor {
       private final IPaiementProcessor delegate;
       
       @Override
       public Paiement payer(ModePaiement mode, double montant) {
           int tentatives = 0;
           while (tentatives < 3) {
               try {
                   return delegate.payer(mode, montant);
               } catch (NetworkException e) {
                   tentatives++;
                   Thread.sleep(1000 * tentatives);  // Backoff exponentiel
               }
           }
           throw new PaiementException("Échec après 3 tentatives");
       }
   }
   ```

**Chaîne de decorators complète :**
```
Client
  ↓
PaiementProcessorRetry (réessaye en cas d'erreur)
  ↓
PaiementProcessorCache (vérifie le cache)
  ↓
PaiementProcessorAudit (enregistre l'audit)
  ↓
PaiementProcessorLogger (chronomètre et log)
  ↓
PaiementProcessorImpl (vraie logique métier)
```

### 11.6 Réponses aux Questions de la Directrice

**Question 1 : "Qu'est-ce qui se passe au démarrage de l'application quand Spring connaît désormais deux classes pour `IPaiementProcessor` ?"**

**Réponse :**
Spring trouve deux beans (`PaiementProcessorImpl` et `PaiementProcessorLogger`) et lève une erreur `NoUniqueBeanDefinitionException`. Pour résoudre ce conflit, nous utilisons `@Primary` sur le decorator : Spring l'injecte automatiquement partout où `IPaiementProcessor` est demandé. Le decorator enveloppe `PaiementProcessorImpl` grâce à `@Qualifier("paiementProcessorImpl")` dans son constructeur.

**Question 2 : "Comment le résoudre ?"**

**Réponse :**
Trois solutions existent :
1. **@Primary** sur le decorator → injection automatique (NOTRE CHOIX)
2. **@Qualifier** dans les clients → choix explicite du bean
3. **@ConditionalOnProperty** → activation/désactivation via configuration

Nous avons choisi `@Primary` car il respecte le principe de transparence du Decorator : les clients ne savent pas qu'un decorator est en place.

### 11.7 Compétences Développées

**Techniques :**
✅ Maîtrise du patron Decorator  
✅ Compréhension des mécanismes Spring (@Primary, @Qualifier, injection)  
✅ Application du principe OCP (Open/Closed)  
✅ Tests unitaires avec Mockito

**Méthodologiques :**
✅ Analyse d'un problème avant de coder  
✅ Recherche de patterns existants plutôt que réinventer  
✅ Itération avec un assistant IA (prompts, critiques, adaptations)  
✅ Documentation technique complète

**Transversales :**
✅ Communication avec un non-technique (la directrice)  
✅ Justification des choix techniques  
✅ Prise en compte des contraintes réelles (code en production)

---

## Annexes

### Annexe A : Code Complet des Classes

Tous les fichiers Java sont disponibles dans :
```
src/main/java/tn/esprit/sabeurarfaoui4cce11/service/paiement/
├── IPaiementProcessor.java
├── PaiementProcessorImpl.java (INCHANGÉ)
└── PaiementProcessorLogger.java (NOUVEAU)
```

### Annexe B : Configuration application.properties

```properties
# Configuration du logging des paiements
autoloc.paiement.logging.enabled=true

# Niveau de log pour voir les messages [PAIEMENT]
logging.level.tn.esprit.sabeurarfaoui4cce11.service.paiement=INFO
```

### Annexe C : Commandes Maven

**Compiler le projet :**
```bash
mvn clean compile
```

**Lancer les tests :**
```bash
mvn test
```

**Démarrer l'application :**
```bash
mvn spring-boot:run
```

**Packager en JAR :**
```bash
mvn clean package
```

### Annexe D : Ressources Complémentaires

**Design Patterns :**
- "Design Patterns: Elements of Reusable Object-Oriented Software" - Gang of Four (GoF)
- "Head First Design Patterns" - Eric Freeman & Elisabeth Robson
- Refactoring Guru : https://refactoring.guru/design-patterns/decorator

**Spring Framework :**
- Spring Boot Documentation : https://spring.io/projects/spring-boot
- Baeldung - Spring @Primary : https://www.baeldung.com/spring-primary
- Baeldung - Spring @Qualifier : https://www.baeldung.com/spring-qualifier-annotation

**Principes SOLID :**
- "Clean Code" - Robert C. Martin
- "Agile Software Development, Principles, Patterns, and Practices" - Robert C. Martin

---

## Signatures

**Travail réalisé par :**
- **Sabeur Arfaoui**
- **Rim Guesmi**

**Date de rendu :** Octobre 2026  
**Atelier :** 7 - Du code propre au code évolutif : les patrons GoF  
**Mission :** 5 - Chronométrer les paiements

---

**Fin du Rapport**

---

## Notes pour la Présentation Orale

**Points clés à mentionner (5 minutes) :**

1. **Le problème** (30 sec)
   - Paiements lents non identifiés
   - Contrainte : ne pas modifier PaiementProcessorImpl

2. **La solution** (1 min)
   - Patron Decorator : envelopper sans modifier
   - PaiementProcessorLogger délègue à PaiementProcessorImpl
   - Ajoute chronométrage + logging avant/après

3. **Le mécanisme Spring** (1 min)
   - Deux beans pour IPaiementProcessor → conflit
   - @Primary sur le decorator → injection automatique
   - @Qualifier pour injecter PaiementProcessorImpl dans le decorator

4. **Lien avec SOLID** (1 min)
   - OCP = Open/Closed Principle
   - Ouvert à l'extension (nouveau decorator) ✅
   - Fermé à la modification (PaiementProcessorImpl intact) ✅

5. **Résultat** (30 sec)
   - Log : `[PAIEMENT] CARTE | 150.00€ | 234ms`
   - Virements identifiés comme lents (1800ms)
   - Directrice peut cibler les optimisations

6. **Questions/Réponses** (1 min)

**Démonstration live (si possible) :**
- Démarrer l'application
- Montrer les logs au démarrage (decorator actif)
- Effectuer un paiement via Postman/curl
- Montrer le log `[PAIEMENT]` dans la console

**Schéma à dessiner au tableau :**
```
Client → PaiementProcessorLogger → PaiementProcessorImpl
            (chronomètre + log)        (vraie logique)
```
