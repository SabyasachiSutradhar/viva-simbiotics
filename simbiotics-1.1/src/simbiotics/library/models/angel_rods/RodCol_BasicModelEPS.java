/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.angel_rods;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.eps.EPSProduction;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.exporters.cell_sampler.CellOrientationExporter;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class RodCol_BasicModelEPS extends Model {
    public static void main(String[] args){
        initialise(RodCol_BasicModelEPS.class);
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

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsCompleteFixed(8), new Interactions(), new Friction(5.0)));
     //   definePhysics(new StandardPhysics(new CollisionsCompleteFixed(8), new AngularBonds(4), new Interactions(), new Friction(4), new Gravity(0.2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        double diameter = 1.0;
        Sphere sphere = new Sphere(diameter);
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});

        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.1);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new EPSProduction(), "eps");

        // SPECIES DEFINITIONS
        defineCellSpecies(new CellSpecies("rod_species", new Color(70, 220, 15, 255), rod_body, "growth", "mitosis", "eps"));

        // CELL POSITIONS
        defineCellAtPosition("rod_species", new double[]{0.0, -(world_y/2) + diameter, 0.0});

        defineExporter(new CellOrientationExporter(25), "orientation");
        defineSchedule(new ExportPeriodically(1.0));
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
