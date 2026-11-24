/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains.tubular;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.video.Camera;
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
public class Model_CapsularBodyColony2D extends Model {
    public static void main(String[] args){
        initialise(Model_CapsularBodyColony2D.class);
    }

    double world_x = 300;
    double world_y = 25;
    double world_z = 300;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        SimbioticsConfig.verlet_update = 50;
        SimbioticsConfig.complex_workers = 1;
        SimbioticsConfig.slot_resolution = 30;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
        //defineBoundary(Axis.X, new CyclicalBoundary());
        //defineBoundary(Axis.Y, new CyclicalBoundary());
        //defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCapsular(), new Interactions(), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        // CELL BODY
        double radius = 1.0;
        Sphere sphere = new Sphere(radius);
        BacillusMorphology cell_body_3 = new BacillusMorphology();
        cell_body_3.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_3.addGeometry(sphere, new Double[]{3.0, 0.0, 0.0});

        // RUN TUMBLE
        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.15, 0.35);
        run_tumble.setRunForce(0.4);
        defineCellBehaviour(run_tumble, "run_tumble");

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.0001);
        defineCellBehaviour(growth, "growth");

        // CELL ENGINE
        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("species_c", new Color(96, 216, 220, 255), cell_body_3, "growth"));
        defineCellSpecies(new CellSpecies("species_a", new Color(220, 127, 209, 255), cell_body_3, "growth"));
        defineCellSpecies(new CellSpecies("species_b", new Color(93, 208, 220, 255), cell_body_3, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("species_c", new double[]{0.0, 0.0, 0.0});
        //defineCellAtPosition("species_a", new double[]{-40, 0.0, 0.0});
        //defineCellAtPosition("species_b", new double[]{40, 0.0, 0.0});

        // CAMERA
        Camera camera = new Camera("/home/jonny/desktop/capsules/2D_colony.avi", 1000);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            //World.pause(20000);
        }
    }
}
