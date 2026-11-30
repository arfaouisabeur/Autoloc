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
@Tag(name = "Vehicules", description = "Gestion des véhicules")
public class VehiculeRestController {

    private final VehiculeServicesImpl vehiculeServices;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un véhicule")
    public ResponseEntity<VehiculeResponseDTO> create(@Valid @RequestBody VehiculeRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeServices.createDto(dto));
    }

    @GetMapping
    @Operation(summary = "Lister tous les véhicules")
    public List<VehiculeResumeDTO> findAll() {
        return vehiculeServices.findAllDto();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un véhicule")
    public VehiculeResponseDTO findById(@PathVariable Long id) {
        return vehiculeServices.findByIdDto(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un véhicule")
    public Vehicule update(@PathVariable Long id, @RequestBody Vehicule vehicule) {
        return vehiculeServices.update(id, vehicule);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un véhicule")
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
    public List<VehiculeResumeDTO> findByMarque(@PathVariable String marque) {
        return vehiculeServices.findByMarque(marque);
    }

    @GetMapping("/recherche/categorie/{categorie}/statut/{statut}")
    public List<VehiculeResumeDTO> findByCategorieAndStatut(@PathVariable CategorieVehicule categorie, @PathVariable StatutVehicule statut) {
        return vehiculeServices.findByCategorieAndStatut(categorie, statut);
    }

    @GetMapping("/recherche/tarif/{min}/{max}")
    public List<VehiculeResumeDTO> findByTarifBetween(@PathVariable BigDecimal min, @PathVariable BigDecimal max) {
        return vehiculeServices.findByTarifBetween(min, max);
    }

    @GetMapping("/recherche/modele/{motCle}")
    public List<VehiculeResumeDTO> findByModeleContaining(@PathVariable String motCle) {
        return vehiculeServices.findByModeleContaining(motCle);
    }

    @PostMapping("/recherche/categories")
    public List<VehiculeResumeDTO> findByCategorieIn(@RequestBody List<CategorieVehicule> categories) {
        return vehiculeServices.findByCategorieIn(categories);
    }

    @GetMapping("/recherche/exists/{immatriculation}")
    public boolean existsByImmatriculation(@PathVariable String immatriculation) {
        return vehiculeServices.existsByImmatriculation(immatriculation);
    }

    @GetMapping("/recherche/count/statut/{statut}")
    public long countByStatut(@PathVariable StatutVehicule statut) {
        return vehiculeServices.countByStatut(statut);
    }

    @GetMapping("/recherche/top3-cheapest")
    public List<VehiculeResumeDTO> findTop3Cheapest() {
        return vehiculeServices.findTop3Cheapest();
    }

    @GetMapping("/recherche/agence/{agenceId}")
    public List<VehiculeResumeDTO> findByAgence(@PathVariable Long agenceId) {
        return vehiculeServices.findByAgence(agenceId);
    }

    @GetMapping("/recherche/sans-agence")
    public List<VehiculeResumeDTO> findSansAgence() {
        return vehiculeServices.findSansAgence();
    }

    @GetMapping("/ville/{ville}")
    public List<VehiculeResumeDTO> findByVilleAgence(@PathVariable String ville) {
        return vehiculeServices.findByVilleAgence(ville);
    }

    @GetMapping("/equipement/{libelle}")
    public List<VehiculeResumeDTO> findByEquipement(@PathVariable String libelle) {
        return vehiculeServices.findByEquipement(libelle);
    }

    @GetMapping("/avec-au-moins/{n}/equipements")
    public List<VehiculeResumeDTO> findAvecAuMoinsNEquipements(@PathVariable long n) {
        return vehiculeServices.findAvecAuMoinsNEquipements(n);
    }

    @GetMapping("/reserves-par-client/{clientId}")
    public List<VehiculeResumeDTO> findReservesParClient(@PathVariable Long clientId) {
        return vehiculeServices.findReservesParClient(clientId);
    }

    @GetMapping("/jamais-reserves")
    public List<VehiculeResumeDTO> findJamaisReserves() {
        return vehiculeServices.findJamaisReserves();
    }

    @GetMapping("/en-maintenance-le/{date}")
    public List<VehiculeResumeDTO> findEnMaintenanceLe(@PathVariable LocalDate date) {
        return vehiculeServices.findEnMaintenanceLe(date);
    }

    @GetMapping("/statistiques/par-agence")
    public List<NbVehiculesAgenceDTO> compterParAgence() {
        return vehiculeServices.compterParAgence();
    }
}
