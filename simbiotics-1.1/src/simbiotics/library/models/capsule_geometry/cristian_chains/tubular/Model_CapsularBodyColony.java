/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains.tubular;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.ModularCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_CapsularBodyColony extends Model {
    public static void main(String[] args){
        initialise(Model_CapsularBodyColony.class);
    }

    double world_x = 100;
    double world_y = 25;
    double world_z = 100;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
        //defineBoundary(Axis.X, new CyclicalBoundary());
        //defineBoundary(Axis.Y, new CyclicalBoundary());
        //defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(6), new AngularBonds(4), new Interactions(), new Friction(4), new Gravity(0.2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        // CELL BODY
        double radius = 1.0;
        Sphere sphere = new Sphere(radius);
        BacillusMorphology cell_body_3 = new BacillusMorphology();
        cell_body_3.setBodyType("tubular");
        cell_body_3.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_3.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // RUN TUMBLE
        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.15, 0.35);
        run_tumble.setRunForce(0.4);
        defineCellBehaviour(run_tumble, "run_tumble");

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.01);
        defineCellBehaviour(growth, "growth");

        // CELL ENGINE
        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("species_c", new Color(70, 220, 15, 255), cell_body_3, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("species_c", new double[]{0.0, -(world_y/2) + radius, 0.0});

        // CAMERA
      /*  Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
        }
    }
}
