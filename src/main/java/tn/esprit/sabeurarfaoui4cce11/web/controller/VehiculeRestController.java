package tn.esprit.sabeurarfaoui4cce11.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.sabeurarfaoui4cce11.domain.CategorieVehicule;
import tn.esprit.sabeurarfaoui4cce11.domain.StatutVehicule;
import tn.esprit.sabeurarfaoui4cce11.domain.Vehicule;
import tn.esprit.sabeurarfaoui4cce11.service.impls.VehiculeServicesImpl;
import tn.esprit.sabeurarfaoui4cce11.web.dto.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/vehicules")
@RequiredArgsConstructor
@Tag(name = "Vehicules", description = "Gestion des véhicules de location")
public class VehiculeRestController {

    private final VehiculeServicesImpl vehiculeServices;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un nouveau véhicule", description = "Crée un véhicule avec validation des champs")
    public ResponseEntity<VehiculeResponseDTO> create(@Valid @RequestBody VehiculeRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeServices.createDto(dto));
    }

    @GetMapping
    @Operation(summary = "Lister tous les véhicules", description = "Retourne la liste simplifiée de tous les véhicules")
    public List<VehiculeResumeDTO> findAll() {
        return vehiculeServices.findAllDto();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un véhicule par ID", description = "Retourne les détails complets d'un véhicule avec ses équipements")
    public VehiculeResponseDTO findById(@PathVariable Long id) {
        return vehiculeServices.findByIdDto(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un véhicule", description = "Met à jour les informations d'un véhicule existant")
    public Vehicule update(@PathVariable Long id, @RequestBody Vehicule vehicule) {
        return vehiculeServices.update(id, vehicule);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un véhicule", description = "Supprime définitivement un véhicule de la base")
    public void deleteById(@PathVariable Long id) {
        vehiculeServices.deleteById(id);
    }

    @PutMapping("/{idVehicule}/agences/{idAgence}")
    public Vehicule assignToAgence(@PathVariable Long idVehicule, @PathVariable Long idAgence) {
        return vehiculeServices.assignToAgence(idVehicule, idAgence);
    }

    @PutMapping("/{idVehicule}/equipements/{idEquipement}")
    public Vehicule assignEquipementToVehicule(@PathVariable Long idVehicule, @PathVariable Long idEquipement) {
        return vehiculeServices.assignEquipementToVehicule(idVehicule, idEquipement);
    }

    @DeleteMapping("/{idVehicule}/equipements/{idEquipement}")
    public Vehicule desaffecterEquipementFromVehicule(@PathVariable Long idVehicule, @PathVariable Long idEquipement) {
        return vehiculeServices.desaffecterEquipementFromVehicule(idVehicule, idEquipement);
    }

    @PostMapping("/agence/{idAgence}")
    @ResponseStatus(HttpStatus.CREATED)
    public Vehicule addAndAssignToAgence(@RequestBody Vehicule vehicule, @PathVariable Long idAgence) {
        return vehiculeServices.addAndAssignToAgence(vehicule, idAgence);
    }

    @GetMapping("/recherche/marque/{marque}")
    @Operation(summary = "K1: Rechercher par marque", description = "Keywords method - findByMarque")
    public List<VehiculeResumeDTO> findByMarque(@PathVariable String marque) {
        return vehiculeServices.findByMarque(marque);
    }

    @GetMapping("/recherche/categorie/{categorie}/statut/{statut}")
    @Operation(summary = "K2: Rechercher par catégorie ET statut", description = "Keywords method - findByCategorieAndStatut")
    public List<VehiculeResumeDTO> findByCategorieAndStatut(@PathVariable CategorieVehicule categorie, @PathVariable StatutVehicule statut) {
        return vehiculeServices.findByCategorieAndStatut(categorie, statut);
    }

    @GetMapping("/recherche/tarif/{min}/{max}")
    @Operation(summary = "K3: Rechercher par plage de tarifs (trié)", description = "Keywords method - Between + OrderBy")
    public List<VehiculeResumeDTO> findByTarifBetween(@PathVariable BigDecimal min, @PathVariable BigDecimal max) {
        return vehiculeServices.findByTarifBetween(min, max);
    }

    @GetMapping("/recherche/modele/{motCle}")
    @Operation(summary = "K4: Rechercher par mot-clé dans modèle", description = "Keywords method - Containing (case insensitive)")
    public List<VehiculeResumeDTO> findByModeleContaining(@PathVariable String motCle) {
        return vehiculeServices.findByModeleContaining(motCle);
    }

    @PostMapping("/recherche/categories")
    @Operation(summary = "K5: Rechercher par liste de catégories", description = "Keywords method - In clause")
    public List<VehiculeResumeDTO> findByCategorieIn(@RequestBody List<CategorieVehicule> categories) {
        return vehiculeServices.findByCategorieIn(categories);
    }

    @GetMapping("/recherche/exists/{immatriculation}")
    @Operation(summary = "K6: Vérifier si immatriculation existe", description = "Keywords method - Exists (retourne boolean)")
    public boolean existsByImmatriculation(@PathVariable String immatriculation) {
        return vehiculeServices.existsByImmatriculation(immatriculation);
    }

    @GetMapping("/recherche/count/statut/{statut}")
    @Operation(summary = "K7: Compter véhicules par statut", description = "Keywords method - Count (retourne long)")
    public long countByStatut(@PathVariable StatutVehicule statut) {
        return vehiculeServices.countByStatut(statut);
    }

    @GetMapping("/recherche/top3-cheapest")
    @Operation(summary = "K8: Top 3 véhicules les moins chers", description = "Keywords method - Top3 + OrderBy")
    public List<VehiculeResumeDTO> findTop3Cheapest() {
        return vehiculeServices.findTop3Cheapest();
    }

    @GetMapping("/recherche/agence/{agenceId}")
    @Operation(summary = "K9: Rechercher par agence", description = "Keywords method - Navigation vers relation")
    public List<VehiculeResumeDTO> findByAgence(@PathVariable Long agenceId) {
        return vehiculeServices.findByAgence(agenceId);
    }

    @GetMapping("/recherche/sans-agence")
    @Operation(summary = "K10: Véhicules sans agence", description = "Keywords method - IsNull")
    public List<VehiculeResumeDTO> findSansAgence() {
        return vehiculeServices.findSansAgence();
    }

    @GetMapping("/ville/{ville}")
    @Operation(summary = "J1: Rechercher par ville d'agence", description = "JPQL - Join vers Agence")
    public List<VehiculeResumeDTO> findByVilleAgence(@PathVariable String ville) {
        return vehiculeServices.findByVilleAgence(ville);
    }

    @GetMapping("/equipement/{libelle}")
    @Operation(summary = "J2: Rechercher par équipement", description = "JPQL - Join ManyToMany")
    public List<VehiculeResumeDTO> findByEquipement(@PathVariable String libelle) {
        return vehiculeServices.findByEquipement(libelle);
    }

    @GetMapping("/avec-au-moins/{n}/equipements")
    @Operation(summary = "J3: Véhicules avec minimum N équipements", description = "JPQL - GROUP BY + HAVING")
    public List<VehiculeResumeDTO> findAvecAuMoinsNEquipements(@PathVariable long n) {
        return vehiculeServices.findAvecAuMoinsNEquipements(n);
    }

    @GetMapping("/reserves-par-client/{clientId}")
    @Operation(summary = "J4: Véhicules réservés par client", description = "JPQL - Join via Reservation")
    public List<VehiculeResumeDTO> findReservesParClient(@PathVariable Long clientId) {
        return vehiculeServices.findReservesParClient(clientId);
    }

    @GetMapping("/jamais-reserves")
    @Operation(summary = "J5: Véhicules jamais réservés", description = "JPQL - IS EMPTY")
    public List<VehiculeResumeDTO> findJamaisReserves() {
        return vehiculeServices.findJamaisReserves();
    }

    @GetMapping("/en-maintenance-le/{date}")
    @Operation(summary = "J6: Véhicules en maintenance à une date", description = "JPQL - Date BETWEEN")
    public List<VehiculeResumeDTO> findEnMaintenanceLe(@PathVariable LocalDate date) {
        return vehiculeServices.findEnMaintenanceLe(date);
    }

    @GetMapping("/statistiques/par-agence")
    @Operation(summary = "J8: Statistiques par agence", description = "JPQL - GROUP BY avec DTO projection")
    public List<NbVehiculesAgenceDTO> compterParAgence() {
        return vehiculeServices.compterParAgence();
    }
}
