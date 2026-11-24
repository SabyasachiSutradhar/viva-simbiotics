/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains.tubular;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Geometry;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.physics.forces.AngularBonds;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.GeometryCollisions;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.ModularCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_ChainedTubularCollisions extends Model {
    public static void main(String[] args){
        initialise(Model_ChainedTubularCollisions.class);
    }

    double world_x = 75;
    double world_y = 50;
    double world_z = 75;
    CollisionLineDrawer drawer = new CollisionLineDrawer();
    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
      //  defineBoundary(Axis.X, new CyclicalBoundary());
      //  defineBoundary(Axis.Y, new CyclicalBoundary());
      //  defineBoundary(Axis.Z, new CyclicalBoundary());


        defineDrawer(drawer);
        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new GeometryCollisions(drawer), new AngularBonds(3.0), new Interactions(), new Friction(0.001)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        ChainedMorphology cell_body_1 = new ChainedMorphology();
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, -4.0}, true);
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, -3.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, -2.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, -1.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 1.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 2.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 3.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 4.0});
        cell_body_1.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 5.0});

        ChainedMorphology cell_body_2 = new ChainedMorphology();
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});
        cell_body_2.addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 0.0});


        BacillusMorphology cell_body_3 = new BacillusMorphology();
        cell_body_3.length = 2;
        cell_body_3.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_3.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});

        BacillusMorphology cell_body_4 = new BacillusMorphology();
        cell_body_4.length = 2;
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 2.0});

        BacillusMorphology cell_body_4b = new BacillusMorphology();
        cell_body_4b.length = 2;
        cell_body_4b.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_4b.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 2.0});


        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.15, 0.35);
        run_tumble.setRunForce(0.4);
        defineCellBehaviour(run_tumble, "run_tumble");

        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), cell_body_1));
        defineCellSpecies(new CellSpecies("species_b", new Color(70, 220, 15, 175), cell_body_2));
        defineCellSpecies(new CellSpecies("species_c", new Color(70, 220, 15, 175), cell_body_3));
        defineCellSpecies(new CellSpecies("species_d", new Color(70, 220, 15, 175), cell_body_4));
        defineCellSpecies(new CellSpecies("species_db", new Color(70, 220, 15, 175), cell_body_4b));

        offset(0.5);
        //headon();
        //sideon();
        //defineCells("species_c");
       // defineCellAtPosition("species_a", new double[]{-9.5, 0.0, 0.5});
        //defineCellAtPosition("species_b", new double[]{0.0, 0.0, 0.0});
       // definePopulation("species_e", 10);
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, world_z/3});
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, -world_z/3});
        //definePopulationInCircle(new Pair("species_b", 20), new Pair(90.0, new double[]{0.0, 0.0, 0.0}));
        // define the cell populations

       /* Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 1);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");*/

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


    public void offset(double amount){

        double z = -9;
        defineCellAtPosition("species_a", new double[]{0, -0.0, -z}, "c1");
        defineCellAtPosition("species_b", new double[]{-20, -0.0, -z - amount}, "c2");


        //defineCellAtPosition("species_c", new double[]{-1, -0.0, z}, "c3");
        //defineCellAtPosition("species_d", new double[]{1, -0.0, z - amount}, "c4");
    }

    public void headon(){
        double x = 3;
        defineCellAtPosition("species_c", new double[]{x, -0.0, 0}, "c1");
        defineCellAtPosition("species_c", new double[]{-x, -0.0, 0}, "c2");
    }
    public void sideon(){
        double x = 3;
        defineCellAtPosition("species_d", new double[]{x, -0.0, 0}, "c1");
        defineCellAtPosition("species_db", new double[]{-x, -0.0, 0}, "c2");
    }
    public void angled(){

        double z = -6;
        defineCellAtPosition("species_a", new double[]{0.5, -9.5, -z-2.5}, "c1");
        defineCellAtPosition("species_a", new double[]{-0, -9.5, -z}, "c2");


        defineCellAtPosition("species_a", new double[]{-1, -9.5, z-2.5}, "c3");
        defineCellAtPosition("species_a", new double[]{-1.5, -9.5, z}, "c4");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
           // ((Capsule)getCell("c1").getGeometry()).coordinate_system.turnToDirection(new double[]{0.0, 0.0, 1.0});
           // if(getCell("c3") != null)
           //     ((Capsule)getCell("c3").getGeometry()).coordinate_system.turnToDirection(new double[]{0.0, 0.0, 1.0});
            World.pause(3000);
        }

        if(n == 2){
            double force = 2;
            getCell("c1").getBody().applyForce(new double[]{-force, 0.0, 0});
            if(getCell("c3") != null)
                getCell("c3").getBody().applyForce(new double[]{force, 0.0, -0});
        }

        double total_E = 0;
        for(Geometry geometry : World.getInstance().getGeometryList()) {
            double E = (Math.pow(Matrix.norm(geometry.getVelocity()), 2));
            total_E += E;
            //System.out.println("KE: " + E);
        }
       // System.out.println("total_E: " + total_E);
        System.out.println("--------");

        drawer.refresh();

    }


}
