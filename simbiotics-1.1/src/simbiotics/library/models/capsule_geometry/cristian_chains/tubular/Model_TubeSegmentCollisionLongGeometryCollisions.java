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
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.visualisation.graphics.drawers.GeometryIdDrawer;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.morphologies.BacillusMorphology;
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
public class Model_TubeSegmentCollisionLongGeometryCollisions extends Model {
    public static void main(String[] args){
        initialise(Model_TubeSegmentCollisionLongGeometryCollisions.class);
    }

    double world_x = 50;
    double world_y = 25;
    double world_z = 50;

    CollisionLineDrawer drawer = new CollisionLineDrawer();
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

        defineDrawer(new GeometryIdDrawer());
        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new GeometryCollisions(drawer), new AngularBonds(4), new Interactions(), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        double radius = 1;
        Sphere sphere = new Sphere(radius);

        BacillusMorphology cell_body_1 = new BacillusMorphology();
        cell_body_1.setBodyType("tubular");
        cell_body_1.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_1.addGeometry(sphere, new Double[]{0.0, 0.0, 3.0});

        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.15, 0.35);
        run_tumble.setRunForce(0.4);
        defineCellBehaviour(run_tumble, "run_tumble");

        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.001);
        defineCellBehaviour(growth, "growth_capsule");
        defineCellBehaviour(new ConstantGrowth(0.005), "growth_sphere");
        defineCellBehaviour(new Mitosis(), "mitosis");
        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");

        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 255), cell_body_1));
        defineCellSpecies(new CellSpecies("species_b", new Color(220, 70, 77, 255), sphere));

        //Pair circle = new Pair(10.0, new Double[]{0.0, (-world_y/2) + radius, 0.0});
        //definePopulationInCircleNoOverlaps(new Pair("species_a", 2), circle, 2);
        //definePopulationInCircleNoOverlaps(new Pair("species_b", 50), circle, 2);

        defineCellAtPosition("species_a", new double[]{0.0, 0.0, 0.0});
        defineCellAtPosition("species_b", new double[]{-5, 0.0, 1.5}, "c2");
       /* Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

        defineDrawer(drawer);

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
            World.pause(300);
        }
        getCell("c2").getGeometry().applyForce(new double[]{0.2, 0.0,0.0});
        drawer.refresh();

    }

}
