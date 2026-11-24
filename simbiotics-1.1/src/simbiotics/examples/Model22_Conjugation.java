/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.State;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.gene_transfer.Conjugation;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.reporter.BooleanReporter;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellCondition;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialCellStateActivity;
import simbiotics.library.initial_conditions.InitialPopulationInArea;
import simbiotics.library.links.triggers.conditions.cCondition;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model22_Conjugation extends Model {
    public static void main(String[] args){
        initialise(Model22_Conjugation.class);
    }

    public static double world_x = 500;
    public static double world_y = 25;
    public static double world_z = 500;
    public static double friction_constant = 1.5;
    public static double gravity_constant = 0.5;
    public static double growth_rate = 0.1;
    public static double time_step = 0.01;
    public static double length = 1.5;
    public static double sample_time = 1.0;
    public static double image_time = 25.0;

    public void build(){

        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(length * 7), new Interactions(), new Friction(friction_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        double radius = 0.5;
        defineMorphology(new BacillusMorphology(length, radius), "rod");
       // rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        //rod_body.addGeometry(sphere, new Double[]{length, 0.0, 0.0});

        State state = new State("gene", true);
        States states = new States();
        states.add(state);
        State state2 = new State("gene", true);
        States states2 = new States();
        states2.add(state2);

        defineState(state, "gene");


        defineCondition(new cCondition("gene", "==", "true"), "is_infected");
        defineCondition(new cCondition("gene", "==", "false"), "is_not_infected");


        // GROWTH
        ConstantGrowth growth = new ConstantGrowth(growth_rate);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new Conjugation("gene", 0.001), "conjugation");
        defineCellBehaviour(new BooleanReporter("gene"), "boolean_reporter");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(102, 138, 220, 255), states, "rod", "growth", "mitosis", "conjugation", "boolean_reporter"));
        defineCellSpecies(new CellSpecies("rod_species2", new Color(220, 192, 125, 255), states2, "rod", "growth", "mitosis", "conjugation", "boolean_reporter"));

        defineInitialCondition(new InitialPopulationInArea("rod_species", 40, Maths.generateEmpty3DVector(), new double[]{20, 0, 20}), "initial1");
        defineInitialCondition(new InitialPopulationInArea("rod_species2", 40, Maths.generateEmpty3DVector(), new double[]{20, 0, 20}), "initial2");
        defineInitialCondition(new InitialCellStateActivity("rod_species", "gene", false), "initial_state");
        defineExporter(new GeometryImageExporter(image_time), "geometry_image");
        defineSchedule(new ExportPeriodically(sample_time));

        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new WorldTime(), "time");
        sampler.addSample(new ExecutionTime(), "exec_time");
        sampler.addSample(new CellNumber("rod_species"), "rod_species");
        sampler.addSample(new CellNumber("rod_species2"), "rod_species2");
        sampler.addSample(new CellCondition("is_infected"), "infected");
        sampler.addSample(new CellCondition("is_not_infected"), "not_infected");
        defineExporter(sampler, "sampler");

    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
