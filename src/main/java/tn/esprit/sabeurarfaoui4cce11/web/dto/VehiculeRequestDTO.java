package tn.esprit.sabeurarfaoui4cce11.web.dto;

import jakarta.validation.constraints.*;
import tn.esprit.sabeurarfaoui4cce11.domain.CategorieVehicule;
import tn.esprit.sabeurarfaoui4cce11.domain.StatutVehicule;

import java.math.BigDecimal;

public record VehiculeRequestDTO(
        @NotBlank(message = "L'immatriculation est obligatoire")
        @Pattern(regexp = "\\d{3}[A-Z]{2}\\d{4}", message = "Format: 120TU1001")
        String immatriculation,

        @NotBlank(message = "La marque est obligatoire")
        @Size(max = 50, message = "Maximum 50 caractères")
        String marque,

        @NotBlank(message = "Le modèle est obligatoire")
        @Size(max = 50, message = "Maximum 50 caractères")
        String modele,

        @NotNull(message = "La catégorie est obligatoire")
        CategorieVehicule categorie,

        @NotNull(message = "Le tarif est obligatoire")
        @Positive(message = "Le tarif doit être positif")
        BigDecimal tarifJournalier,

        @NotNull(message = "Le statut est obligatoire")
        StatutVehicule statut,

        @NotNull(message = "L'agence est obligatoire")
        Long agenceId
) {}
