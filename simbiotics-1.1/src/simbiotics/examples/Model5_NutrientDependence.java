package simbiotics.examples;

import simbiotics.library.behaviour.grn.systems.DifferentialGRNexp4j;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.initial_conditions.InitialChemicalConcentration;
import simbiotics.library.structures.DifferentialEquation;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.core.model.Model;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model5_NutrientDependence extends Model {
    public static void main(String[] args){
        initialise( Model5_NutrientDependence.class);
    }

    public void build() {
        defineWorldSize(100, 10, 100);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(1), new Brownian(2.2), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());

        // define chemicals
        defineChemicalSpecies(new Chemical("S1", 5, 0.1));
        defineChemicalSpecies(new Chemical("S2", 5, 0.1));

        // cell behaviours
        DifferentialGRNexp4j grn = new DifferentialGRNexp4j();
        grn.species_list = "S1, mass";
        grn.parameters = "max_growth_rate = 0.1, S1_half_saturation_constant = 0.001, S1_consumption_rate = 0.05, maintenance_cost = 0.002";

        DifferentialEquation eq = new DifferentialEquation();
        eq.id = "mass";
        eq.equation = "max_growth_rate * (S1 / (S1_half_saturation_constant + S1)) - maintenance_cost";

        DifferentialEquation eq2 = new DifferentialEquation();
        eq2.id = "S1";
        eq2.equation = "-S1 * S1_consumption_rate";

        grn.equations.put("mass", eq);
        grn.equations.put("S1", eq2);

        // define the metabolism module
        defineCellBehaviour(grn, "metabolism");



        DifferentialGRNexp4j grn2 = new DifferentialGRNexp4j();
        grn2.species_list = "S2, mass";
        grn2.parameters = "max_growth_rate = 0.1, S2_half_saturation_constant = 0.001, S2_consumption_rate = 0.05, maintenance_cost = 0.002";

        DifferentialEquation eq3 = new DifferentialEquation();
        eq3.id = "mass";
        eq3.equation = "max_growth_rate * (S2 / (S2_half_saturation_constant + S2)) - maintenance_cost";

        DifferentialEquation eq4 = new DifferentialEquation();
        eq4.id = "S2";
        eq4.equation = "-S2 * S2_consumption_rate";

        grn2.equations.put("mass", eq3);
        grn2.equations.put("S2", eq4);

        // define the metabolism module
        defineCellBehaviour(grn2, "metabolism2");



        // Mitosis
        defineCellBehaviour(new Mitosis(), "mitosis");


        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("S1", 1, false, true));
        defineCellBehaviour(membrane, "membrane");

        Membrane membrane2 = new Membrane();
        membrane2.membrane_fluxes.add(new MembraneFlux("S2", 1, false, true));
        defineCellBehaviour(membrane2, "membrane2");

        // morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // cell species
        defineCellSpecies(new CellSpecies("species1", new Color(91, 123, 205, 172), "sphere", "metabolism", "membrane", "mitosis"));
        defineCellSpecies(new CellSpecies("species2", new Color(165, 145, 53, 171), "sphere", "metabolism2", "membrane2", "mitosis"));

        defineInitialCondition(new InitialChemicalConcentration("S1", 10, new double[]{-40, 0, 0}), "initial_S1");
        defineInitialCondition(new InitialChemicalConcentration("S2", 10, new double[]{40, 0, 0}), "initial_S2");

        defineInitialCondition(new InitialPopulation("species1", 50), "initial1");
        defineInitialCondition(new InitialPopulation("species2", 50), "initial2");
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
