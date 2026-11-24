/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.stresstests.capsules_vs_spheres;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.TubularNutrientGrowth;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.exporters.physical_dynamics.MSDExporter;
import simbiotics.library.exporters.physical_dynamics.VACExporter;
import simbiotics.library.exporters.physical_dynamics.VelocityExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.ModularCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.model.Model;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class CapSph_SpheresBoth extends Model {
    public static void main(String[] args){
        initialise(CapSph_SpheresBoth.class);
    }

    double world_x = 600;
    double world_y = 25;
    double world_z = 600;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 30.0);

        //SimbioticsConfig.results_dir = "/home/jonny/desktop/capsules/not_exponential/";
        SimbioticsConfig.verlet_update = 40;
        //SimbioticsConfig.complex_workers = 1;
        SimbioticsConfig.slot_resolution = 50;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
        //defineBoundary(Axis.X, new CyclicalBoundary());
        //defineBoundary(Axis.Y, new CyclicalBoundary());
        //defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Interactions(), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        StandardDiffusion diffusion = new StandardDiffusion();
        diffusion.static_fields = true;
        defineDiffusion(diffusion);
        defineChemicalSpecies(new Chemical("food", 0, 0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        // CELL BODY
        double radius = 1.0;
        Sphere sphere = new Sphere(radius);
        BacillusMorphology cell_body_3 = new BacillusMorphology();
        cell_body_3.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_3.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});

        // RUN TUMBLE

        // GROWTH
        TubularNutrientGrowth growth = new TubularNutrientGrowth(0.00028);
        defineCellBehaviour(growth, "growth");

        // CELL ENGINE
        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");


        defineCellBehaviour(new ConstantGrowth(0.0035), "growth_sphere");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new RandomWalk(0.2), "random_walk");
        RunTumble run_tumble = new RunTumble(0.07, 0.35);
        run_tumble.setRunForce(0.075);
        defineCellBehaviour(run_tumble, "run_tumble");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("sphere", new Color(200, 220, 118, 150), new Sphere(), "growth_sphere", "mitosis"));
        defineCellSpecies(new CellSpecies("sphere2", new Color(148, 220, 198, 150), new Sphere(), "growth_sphere", "mitosis"));
        defineCellSpecies(new CellSpecies("species_c", new Color(220, 104, 168, 255), cell_body_3, "growth"));
        defineCellSpecies(new CellSpecies("species_a", new Color(100, 117, 220, 255), cell_body_3, "growth"));
        defineCellSpecies(new CellSpecies("species_b", new Color(220, 136, 87, 255), cell_body_3, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("sphere", new double[]{0.0, 0.0, 0.0});
        defineCellAtPosition("species_a", new double[]{2.0, 0.0, 0.0});
       // defineCellAtPosition("species_a", new double[]{-3, 0.0, 3});
        //defineCellAtPosition("species_b", new double[]{0.0, 0.0, -4});
        //definePopulationInCircleNoOverlaps(new Pair("sphere", 10), new Pair(world_x/4.2, new Double[]{0.0, 0.0, 0.0}), 4.0);
        //definePopulationInCircleNoOverlaps(new Pair("sphere2", 10), new Pair(world_x/4.2, new Double[]{0.0, 0.0, 0.0}), 4.0);
       // definePopulationInCircleNoOverlaps(new Pair("species_a", 5), new Pair(world_x/12, new Double[]{0.0, 0.0, 0.0}), 4.0);
       // definePopulationInCircleNoOverlaps(new Pair("species_b", 5), new Pair(world_x/12, new Double[]{0.0, 0.0, 0.0}), 4.0);
       // definePopulationInCircleNoOverlaps(new Pair("species_c", 5), new Pair(world_x/12, new Double[]{0.0, 0.0, 0.0}), 4.0);

        defineExporter(new TimersExporter(25), "timers_data");
        defineExporter(new MSDExporter(25), "msd_data");
        defineExporter(new VACExporter(25), "vac_data");
        defineExporter(new VelocityExporter(25), "velocity_data");
        defineExporter(new GeometryImageExporter(600), "geometry_image");

        Sampler sample_exporter = new Sampler(25);
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new CellNumber("species_b"), "species_b");
        sample_exporter.addSample(new CellNumber("species_c"), "species_c");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("food"), "total_nutrient");
       // sample_exporter.addSample(new CellNumber("sphere"), "sphere");
        //sample_exporter.addSample(new CellNumber("sphere2"), "sphere2");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "sample_data");
        defineSchedule(new ExportPeriodically(25), "export_periodically");

        // CAMERA
        /*Camera camera = new Camera(SimbioticsConfig.results_dir + "2D_colony.avi", 1000);
        camera.setFrameRate(25);
        defineDevice(camera, "camera");*/

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.getInstance().setExtracellularConcentrationEverywhere("food", 0.25);
            World.pause(0);
        }
    }
}
