package simbiotics.examples.additionals;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.ChemicalSamplingMode;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.ChemicalFlux;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model5a_NutrientDependence extends Model {
    public static void main(String[] args){
        initialise( Model5a_NutrientDependence.class);
    }

    public void build() {
        defineWorldSize(100, 10, 100);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(1), new Brownian(2.2), new Friction(2)));
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("oxygen", 1, 0.0));
        defineCellBehaviour(new Chemotaxis("oxygen"), "oxygen_chemotaxis");

        // set up oxygen metabolism
        KineticReaction oxygen_reaction = new KineticReaction("oxygen_reaction");
        oxygen_reaction.mode = ChemicalSamplingMode.EXTRACELLULAR;
        oxygen_reaction.setAutocatalytic(true);
        oxygen_reaction.setMaxRate(0.2);
        oxygen_reaction.setYield(1.0);
        oxygen_reaction.setCatalyst("biomass");
        oxygen_reaction.addKineticFactor(new MonodKinetic("oxygen", 1e-25));
        ReactionKineticGrowth oxygen_metabolism = new ReactionKineticGrowth();
        oxygen_metabolism.addReaction(oxygen_reaction);
        oxygen_metabolism.addYield("oxygen", -2.0);
        oxygen_metabolism.addYield("no2", 1.0);
        oxygen_metabolism.addYield("biomass", 1.0);
        defineCellBehaviour(oxygen_metabolism, "oxygen_metabolism");

        defineCellBehaviour(new Mitosis(), "mitosis");
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("oxygen_consumer", new Color(70, 220, 15, 175), "sphere", "oxygen_metabolism", "oxygen_chemotaxis", "mitosis"));

        defineDevice(new ChemicalSource(new double[]{0.0, 4, 0.0}, new ChemicalFlux("oxygen", 1000)), "oxygen_source");
        defineInitialCondition(new InitialPopulation("oxygen_consumer", 1), "initial1");
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("examples/models/5_nutrients.json");
        }
    }
}
