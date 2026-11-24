/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods.col;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class COL_BaseModel extends Model {
    public static void main(String[] args){
        initialise(COL_BaseModel.class);
    }

    public static String video_name = "colony";
    public static String results_dir = "results/COL/";

    public static boolean pause = false;
    public static int pause_duration = 0;

    public static boolean record = false;
    public static int frame_interval = 1;
    public static int frame_rate = 15;

    public static double time_step = 0.01;

    public static double world_x = 100;
    public static double world_y = 25;
    public static double world_z = 100;

    public static double friction_constant = 1.0;
    public static double gravity_constant = 0.1;

    public static double growth_rate = 0.1;

    public static double cell_length = 1.0;
    public static double cell_diameter = 1.0;

    public void build(){

        Constants.defineConstant("TIME_STEP", time_step);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        defineResultsDirectory(results_dir);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(8), new Interactions(), new Friction(friction_constant), new Gravity(gravity_constant)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        Sphere sphere = new Sphere(cell_diameter);
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{cell_length, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(growth_rate);
        defineCellBehaviour(growth, "growth");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(70, 220, 15, 255), rod_body, "growth"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, -(world_y/2) + cell_diameter, 0.0});

        // CAMERA
        if(record){
            Camera camera = new Camera(SimbioticsConfig.results_dir + video_name, frame_interval);
            camera.setFrameRate(frame_rate);
            defineDevice(camera, "camera");
        }
    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            if(pause)
                World.pause(pause_duration);
        }
    }
}
