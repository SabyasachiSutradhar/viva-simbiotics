/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 *
 * [Model3_Biofilm]
 * Model description:
 *
 * In this model we create two species of bacteria which may form a primitive biofilm.
 * The green species may adhere to the bottom substratum to and form a microcolony, the red species may only adhere to the green species.
 * We start with a well mixed solution of planktonic cells.
 */
public class Model1d_GrowthCurves extends Model {
    public static void main(String[] args){
        initialise(Model1d_GrowthCurves.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(80, 20, 80);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        defineChemicalSpecies(new Chemical("food", 10, 0.2));

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(2));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregation", "aggregate_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(0.001), "growth_a");
        defineCellBehaviour(new ConstantGrowth(0.01), "growth_c");

        // define species_b's substance dependent growth module
        ReactionKineticGrowth dependent_growth = new ReactionKineticGrowth();
        KineticReaction growth_reaction = new KineticReaction("growth_reaction");
        growth_reaction.setAutocatalytic(false);
        growth_reaction.setMaxRate(0.05);
        growth_reaction.setYield(1.0);
        growth_reaction.addKineticFactor(new MonodKinetic("food", 0.005));
        dependent_growth.addReaction(growth_reaction);
        dependent_growth.addYield("food", -1.0);
        dependent_growth.addYield("biomass", 1.0);
        defineCellBehaviour(dependent_growth, "growth_a");
        defineCellBehaviour(new ConstantGrowth(0.000003), "growth_b");

        // states
        States states = new States();
        states.add(new Species("food", "chemical"));

        // membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("food", "active", 0.5);
        defineCellBehaviour(membrane, "membrane");

        // chemotaxis
        Chemotaxis chemotaxis = new Chemotaxis();
        chemotaxis.setChemoattractant("food");
        defineCellBehaviour(chemotaxis, "chemotaxis");

        // mitosis
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, new Sphere(0.9), "aggregate_a", "growth_a", "chemotaxis", "membrane", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.2), "aggregate_b", "growth_c"));

        ArrayList<ChemicalFlux> fluxes = new ArrayList<>();
        fluxes.add(new ChemicalFlux("food", 0.1));
        defineDevice(new Chemostat(fluxes, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "chemostat");

        // define the cell populations
        definePopulation("species_a", 25);
        definePopulation("species_b", 0);
    }

    int n = 0;
    public void prestep(){

    }
}
