/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains.tubular;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.ModularCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_CollisionsBodyTypes extends Model {
    public static void main(String[] args){
        initialise(Model_CollisionsBodyTypes.class);
    }

    double world_x = 75;
    double world_y = 50;
    double world_z = 75;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsComplete(), new AngularBonds(4), new Interactions(), new Friction(1)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        ChainedMorphology cell_body_1 = new ChainedMorphology();
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{11.0, 0.0, 0.0}, true);
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0}, "tubular");
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{-1.0, 0.0, 0.0}, "tubular");
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{-2.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{-5.0, 0.0, 0.0}, "tubular");

        ChainedMorphology cell_body_2 = new ChainedMorphology();
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 1.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 2.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 3.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 4.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 5.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 6.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 7.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 8.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 9.0});

        BacillusMorphology cell_body_3 = new BacillusMorphology();
        cell_body_3.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_3.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 0.0});

        BacillusMorphology cell_body_4 = new BacillusMorphology();
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 1.0});
        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.15, 0.35);
        run_tumble.setRunForce(0.4);
        defineCellBehaviour(run_tumble, "run_tumble");

        defineCellBehaviour(new RandomWalk(2), "random_walk");
        defineCellBehaviour(new RunTumbleProportionalNeighbours(0.25, 0.35), "run_tumble");

        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");
        defineCellSpecies(new CellSpecies("chain_x", new Color(70, 220, 15, 255), cell_body_1));
        defineCellSpecies(new CellSpecies("chain_z", new Color(79, 140, 220, 255), cell_body_2));
        defineCellSpecies(new CellSpecies("capsule_x", new Color(220, 144, 75, 255), cell_body_3));
        defineCellSpecies(new CellSpecies("capsule_z", new Color(156, 220, 120, 255), cell_body_4));
        defineCellSpecies(new CellSpecies("sphere_walk", new Color(114, 101, 220, 255), new Sphere(), "random_walk"));
        defineCellSpecies(new CellSpecies("sphere_runtumble", new Color(220, 110, 189, 255), new Sphere(), "run_tumble"));

        //defineCells("species_c");
        defineCellAtPosition("chain_x", new double[]{-10, 0.0, 5.0});
        defineCellAtPosition("chain_z", new double[]{5, 0.0, 0.0});
        defineCellAtPosition("capsule_x", new double[]{10, 0.0, 0.0});
        defineCellAtPosition("capsule_z", new double[]{15, 0.0, -5.0});
        //defineCellAtPosition("sphere", new double[]{20, 0.0, 0.0});
        //defineCellAtPosition("sphere", new double[]{-3.4, 0.0, 0.0}, "c1");
        definePopulation("sphere_walk", 10);
        definePopulation("sphere_runtumble", 10);
       // definePopulation("species_e", 10);
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, world_z/3});
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, -world_z/3});
        //definePopulationInCircle(new Pair("species_b", 20), new Pair(90.0, new double[]{0.0, 0.0, 0.0}));
        // define the cell populations

        Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 300);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");

    }

    public void defineCells(String cell_species){
        double x_spacer = 11;
        double z_spacer = 4;
        int n = 0;
        for(double v_x = (-world_x/2) + x_spacer; v_x < (world_x/2) - x_spacer; v_x += x_spacer){
            for(double v_z = (-world_z / 2) + z_spacer; v_z < (world_z / 2) - z_spacer; v_z += z_spacer){
                defineCellAtPosition(n++ % 2 == 0 ? "species_c" : "species_d", new double[]{v_x, 0, v_z}, "i");
            }
        }
    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(5000);
        }


        if(x == 1)
            if(getCell("c1") != null)
                getCell("c1").getGeometry().applyForce(new double[]{0.0, 0.0, 600});

    }

}
