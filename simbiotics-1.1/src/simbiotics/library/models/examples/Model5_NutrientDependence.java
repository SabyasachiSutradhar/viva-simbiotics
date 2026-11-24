/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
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
        defineChemicalSpecies(new Chemical("oxygen", 50, 0.2));
        defineChemicalSpecies(new Chemical("nitrogen", 9, 0.2));
        defineCellBehaviour(new Sensor("oxygen"), "oxygen_sensor");
        defineCellBehaviour(new Sensor("nitrogen"), "nitrogen_sensor");
        defineCellBehaviour(new Chemotaxis("oxygen"), "oxygen_chemotaxis");
        defineCellBehaviour(new Chemotaxis("nitrogen"), "nitrogen_chemotaxis");

        // set up oxygen metabolism
        ReactionKineticGrowth oxygen_metabolism = new ReactionKineticGrowth();
        KineticReaction oxygen_reaction = new KineticReaction("oxygen_reaction");
        oxygen_reaction.setAutocatalytic(false);
        oxygen_reaction.setMaxRate(0.05);
        oxygen_reaction.setYield(1.0);
        oxygen_reaction.setCatalyst("biomass");
        oxygen_reaction.addKineticFactor(new MonodKinetic("oxygen", 0.0005));
        oxygen_metabolism.addReaction(oxygen_reaction);
        oxygen_metabolism.addYield("oxygen", -2.0);
        oxygen_metabolism.addYield("no2", 1.0);
        oxygen_metabolism.addYield("biomass", 1.0);

        // set up nitrogen metabolism
        ReactionKineticGrowth nitrogen_metabolism = new ReactionKineticGrowth();
        KineticReaction nitrogen_reaction = new KineticReaction("nitrogen_reaction");
        nitrogen_reaction.setAutocatalytic(false);
        nitrogen_reaction.setMaxRate(0.05);
        nitrogen_reaction.setYield(1.0);
        nitrogen_reaction.setCatalyst("biomass");
        nitrogen_reaction.addKineticFactor(new MonodKinetic("nitrogen", 0.0003));
        nitrogen_metabolism.addReaction(nitrogen_reaction);
        nitrogen_metabolism.addYield("oxygen", 0.0);
        nitrogen_metabolism.addYield("no2", -1.0);
        nitrogen_metabolism.addYield("biomass", 1.0);


        defineCellBehaviour(oxygen_metabolism, "oxygen_metabolism");
        defineCellBehaviour(nitrogen_metabolism, "nitrogen_metabolism");
        defineCellSpecies(new CellSpecies("oxygen_consumer", new Color(70, 220, 15, 175), new Sphere(0.8), "oxygen_metabolism", "oxygen_chemotaxis"));
        defineCellSpecies(new CellSpecies("nitrogen_consumer", new Color(216, 58, 58, 175), new Sphere(0.8), "nitrogen_metabolism", "nitrogen_chemotaxis"));

        defineChemicalInterface(new ChemicalSource(new double[]{0.0, 9, 0.0}, new ChemicalFlux("oxygen", 100)), "oxygen_source");
        definePopulation("oxygen_consumer", 100);
        definePopulation("nitrogen_consumer", 100);
    }
}
