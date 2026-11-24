/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.properties.AdhesiveProperty;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Links;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.State;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.links.complex.SurfaceSensor;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;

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
public class Model0_linksstates extends Model {
    public static void main(String[] args){
        initialise(Model0_linksstates.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(80, 20, 80);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        defineSurfaceProperty(new AdhesiveProperty("environmental_structure"), "sticky");

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        //defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary("sticky"));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "cell_adhesion", "aggregate_b");

        // define the cell growth modules
        defineCellBehaviour(new ConstantGrowth(0.002), "growth_a");
        defineCellBehaviour(new ConstantGrowth(0.003), "growth_b");

        // define the morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");


        State state = new State();
        state.setStateId("SESSILE");
        state.setActive(false);
        defineState(state);

        States states = new States();
        states.add(state);

        SurfaceSensor sensor = new SurfaceSensor();
        sensor.state_id = "SESSILE";
        sensor.behaviour_id = "aggregate_a";
        defineLink(sensor, "surface_sensor");

        Links links = new Links();
        links.add(sensor);

        defineInitialCondition(new InitialPopulation("species_a", 100), "initial_population");
        //defineInitialCondition(new InitialPopulation("species_b", 100), "initial_population");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, links, "sphere", "aggregate_a", "growth_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere", "aggregate_b", "growth_b"));

        // define the cell populations
        definePopulation("species_a", 25);
        definePopulation("species_b", 25);
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("/home/jonny/project/biofilm/gui/t.json");
        }
    }
}
