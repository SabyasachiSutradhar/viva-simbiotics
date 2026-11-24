/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.performance_benchmarking;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Perf1_GrowthPlanktonic3DGeneral extends Model {
    public static void main(String[] args){

        SimbioticsConfig.partition_depth = 0;
        SimbioticsConfig.simple_workers = 1;
        SimbioticsConfig.complex_workers = Runtime.getRuntime().availableProcessors();
        SimbioticsConfig.parallel = true;
        SimbioticsConfig.gui = true;


        System.out.println(SimbioticsConfig.complex_workers);
        Constants.defineConstant("TIME_STEP", 0.1);
        Constants.defineConstant("DIVISION_OFFSET", 0.0);

        SimbioticsConfig.slot_resolution = 10;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

        SimbioticsConfig.gui = false;

        SimbioticsConfig.slot_resolution = 20;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

        SimbioticsConfig.slot_resolution = 30;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

        SimbioticsConfig.slot_resolution = 40;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

        SimbioticsConfig.slot_resolution = 50;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

        SimbioticsConfig.slot_resolution = 60;
        SimbioticsConfig.max_nodes_per_pm = 15000;
        initialise(Perf1_GrowthPlanktonic3DGeneral.class);
        experiment_id++;

    }

    static int experiment_id = 0;

    double world_size;
    int population;

    double world_x;
    double world_y;
    double world_z;
    double radius;
    public void build(){

        world_x = 1000;
        world_y = 1000;
        world_z = 1000;
        radius = 1.0;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

       /* defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());*/

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        //defineCellBehaviour(new ConstantGrowth(0.00035), "growth");
        defineCellBehaviour(new ConstantGrowth(0.001, 0), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new RunTumbleProportionalNeighbours(0.25, 0.4), "run_tumble");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(radius), "growth", "mitosis", "run_tumble"));

        // define the cell populations
        defineCellAtPosition("species_a", new double[]{0.0, 0.0, 0.0});

        // DATA COLLECTION
        Sampler sample_exporter = new Sampler("/home/jonny/desktop/", 1);
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new ExecutionTime(), "sim_time");
        defineExporter(sample_exporter, "population_size_exp"+experiment_id);

        /*Sampler sample_exporter2 = new Sampler("/home/jonny/desktop/", 50);
        sample_exporter2.addSample(new RDF(), "rdf");
        defineExporter(sample_exporter2, "population_size_rdf");*/
    }

    public void poststep(){
        if(World.getInstance().getCellList().size() >= 100000)
            Simbiotics.saveAndExit();
    }

}
