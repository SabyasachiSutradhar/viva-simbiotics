/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains.tubular;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.CollisionLineDrawer;
import simbiotics.visualisation.graphics.drawers.GeometryIdDrawer;
import simbiotics.visualisation.graphics.drawers.NeighbourLineDrawer;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.morphologies.BranchingMorphology;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.structures.Position;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.AngularBonds;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.CollisionsComplete;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_CollisionsMixedPopulationBigCapsules extends Model {
    public static void main(String[] args){
        initialise(Model_CollisionsMixedPopulationBigCapsules.class);
    }

    double world_x = 200;
    double world_y = 50;
    double world_z = 200;

    CollisionLineDrawer drawer = new CollisionLineDrawer();
    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 30.0);
        SimbioticsConfig.verlet_update = 1;

        defineDrawer(new GeometryIdDrawer());

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsComplete(drawer), new AngularBonds(1.5), new Interactions(), new Friction(1)));
        defineDrawer(drawer);
        defineDrawer(new NeighbourLineDrawer());
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        ChainedMorphology cell_body_0 = new ChainedMorphology();
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 0.0}, true);
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 0.0});
        cell_body_0.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.1});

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
        cell_body_3.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});

        BacillusMorphology cell_body_4 = new BacillusMorphology();
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 8.0});

        BranchingMorphology cell_body_5 = new BranchingMorphology();
        Sphere actino = new Sphere(1.0, Color.RED);
        cell_body_5.addGeometry(actino, new Position(0.0, 0.0, 0.0), true);
        cell_body_5.addGeometry(actino, new Position(1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        cell_body_5.addGeometry(actino, new Position(2.0, 0.0, 0.4), new Position(1.0, 0.0, 0.2), "tubular");
        cell_body_5.addGeometry(actino, new Position(-1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        cell_body_5.addGeometry(actino, new Position(-3.0, 0.0, 0.4), new Position(-1.0, 0.0, 0.2), "tubular");
        cell_body_5.addGeometry(actino, new Position(-0.0, 0.0, -1.0), new Position(0.0, 0.0, 0.0));
        cell_body_5.addGeometry(actino, new Position(-0.0, 0.0, -3.0), new Position(-0.0, 0.0, -1.0), "tubular");

        BranchingMorphology cell_body_7 = new BranchingMorphology();
        Sphere branch_sphere = new Sphere(1.0, Color.RED);
        cell_body_7.addGeometry(branch_sphere, new Position(0.0, 0.0, 0.0), true);

        cell_body_7.addGeometry(branch_sphere, new Position(1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        cell_body_7.addGeometry(branch_sphere, new Position(7.0, 0.0, 0.4), new Position(1.0, 0.0, 0.2), "tubular");

        cell_body_7.addGeometry(branch_sphere, new Position(-1.0, 0.0, 0.2), new Position(0.0, 0.0, 0.0));
        cell_body_7.addGeometry(branch_sphere, new Position(-8.0, 0.0, 0.4), new Position(-1.0, 0.0, 0.2), "tubular");
        cell_body_7.addGeometry(branch_sphere, new Position(-8.9, 0.0, 1.3), new Position(-8.0, 0.0, 0.4));
        cell_body_7.addGeometry(branch_sphere, new Position(-8.9, 0.0, -0.5), new Position(-8.0, 0.0, 0.4));
        cell_body_7.addGeometry(branch_sphere, new Position(-10.9, 0.0, -3.5), new Position(-8.9, 0.0, -0.5), "tubular");
        cell_body_7.addGeometry(branch_sphere, new Position(-10.9, 0.0, 3.5), new Position(-8.9, 0.0, 1.3), "tubular");

        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -1.0), new Position(0.0, 0.0, 0.0));
        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -3.0), new Position(-0.0, 0.0, -1.0), "tubular");
        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -4.0), new Position(-0.0, 0.0, -3.0));
        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -5.0), new Position(-0.0, 0.0, -4.0));
        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -6.0), new Position(-0.0, 0.0, -5.0));
        cell_body_7.addGeometry(branch_sphere, new Position(-0.0, 0.0, -7.0), new Position(-0.0, 0.0, -6.0));

        ChainedMorphology cell_body_8 = new ChainedMorphology();
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 1.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 2.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 3.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 4.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 5.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 6.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 7.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 8.0}, "tubular");
        cell_body_8.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 9.0}, "tubular");

        // growing rod
        double radius = 1.0;
        Sphere sphere = new Sphere(radius);
        BacillusMorphology cell_body_6 = new BacillusMorphology();
        cell_body_6.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        cell_body_6.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});


        RunTumble run_tumble = new RunTumble(0.15, 0.35);
        run_tumble.setRunForce(10);
        defineCellBehaviour(run_tumble, "run_tumble");
        defineCellBehaviour(new RandomWalk(2), "random_walk");
        // actino body

        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0002;
        defineCellBehaviour(engine, "engine");

        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.0025);
        defineCellBehaviour(growth, "growth");
        defineCellBehaviour(new ConstantGrowth(0.0032), "growth_sphere");
        defineCellBehaviour(new Mitosis(), "mitosis");

        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineMorphology(cell_body_0, "cell_body_0");
        defineMorphology(cell_body_1, "cell_body_1");
        defineMorphology(cell_body_2, "cell_body_2");
        defineMorphology(cell_body_3, "cell_body_3");
        defineMorphology(cell_body_4, "cell_body_4");
        defineMorphology(cell_body_5, "cell_body_5");
        defineMorphology(cell_body_6, "cell_body_6");
        defineMorphology(cell_body_7, "cell_body_7");
        defineMorphology(cell_body_8, "cell_body_8");

        defineCellSpecies(new CellSpecies("chain_swimmer", new Color(125, 147, 220, 255), "cell_body_0", "engine"));
        defineCellSpecies(new CellSpecies("chain_x", new Color(140, 220, 61, 255), "cell_body_1"));
        defineCellSpecies(new CellSpecies("chain_z", new Color(79, 140, 220, 255), "cell_body_2"));
        defineCellSpecies(new CellSpecies("capsule_x", new Color(220, 144, 75, 255), "cell_body_3"));
        defineCellSpecies(new CellSpecies("capsule_z", new Color(156, 220, 120, 255), "cell_body_4"));
        defineCellSpecies(new CellSpecies("capsule_growing", new Color(204, 220, 176, 255), "cell_body_6", "growth"));
        defineCellSpecies(new CellSpecies("capsule_growing2", new Color(149, 171, 220, 255), "cell_body_6", "growth"));
        defineCellSpecies(new CellSpecies("branch", new Color(94, 220, 213, 255), "cell_body_5"));
        defineCellSpecies(new CellSpecies("brancher", new Color(220, 208, 135, 255), "cell_body_7"));
        defineCellSpecies(new CellSpecies("sphere_walk", new Color(114, 101, 220, 255), "sphere", "random_walk"));
        defineCellSpecies(new CellSpecies("sphere_runtumble", new Color(220, 110, 189, 255), "sphere", "run_tumble"));
        defineCellSpecies(new CellSpecies("sphere_growing", new Color(220, 115, 53, 255), "sphere", "growth_sphere", "mitosis"));
        defineCellSpecies(new CellSpecies("tube", new Color(79, 140, 220, 255), "cell_body_8"));
        //defineCells("species_c");
       /* defineCellAtPosition("chain_x", new double[]{-10, 0.0, 5.0});
        defineCellAtPosition("chain_x", new double[]{-7, 0.0, -15.0});
        defineCellAtPosition("chain_x", new double[]{13, 0.0, 15});
        defineCellAtPosition("chain_x", new double[]{13, 0.0, 15});
        defineCellAtPosition("chain_x", new double[]{20, 0.0, -30});
        defineCellAtPosition("chain_z", new double[]{5, 0.0, 0.0});
        defineCellAtPosition("chain_z", new double[]{-35, 0.0, 22});
        defineCellAtPosition("capsule_x", new double[]{10, 0.0, 0.0});
        defineCellAtPosition("capsule_z", new double[]{15, 0.0, -5.0});*/
       /* definePopulationInCircleNoOverlaps(new Pair("sphere_growing", 10), new Pair(world_x / 2, new Double[]{0.0, 0.0, 0.0}), 2.0);
        definePopulationInCircleNoOverlaps(new Pair("capsule_growing", 2), new Pair(world_x / 2, new Double[]{0.0, 0.0, 0.0}), 2.0);
        definePopulationInCircleNoOverlaps(new Pair("capsule_growing2", 2), new Pair(world_x / 2, new Double[]{0.0, 0.0, 0.0}), 2.0);*/
        definePopulationInCircleNoOverlaps(new Pair("capsule_x", 40), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 10);
        definePopulationInCircleNoOverlaps(new Pair("capsule_z", 40), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 10);
        /*definePopulationInCircleNoOverlaps(new Pair("chain_swimmer", 10), new Pair(world_x/3, new Double[]{0.0, 0.0, 0.0}), 12.0);
        definePopulationInCircleNoOverlaps(new Pair("chain_x", 6), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 12.0);
        definePopulationInCircleNoOverlaps(new Pair("chain_z", 6), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 12.0);
        definePopulationInCircleNoOverlaps(new Pair("branch", 10), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 12.0);
        definePopulationInCircleNoOverlaps(new Pair("brancher", 8), new Pair(world_x/2.5, new Double[]{0.0, 0.0, 0.0}), 15.0);
        definePopulationInCircleNoOverlaps(new Pair("tube", 10), new Pair(world_x / 2.5, new Double[]{0.0, 0.0, 0.0}), 12.0);*/
        definePopulationInCircleNoOverlaps(new Pair("sphere_walk", 120), new Pair(world_x/2, new Double[]{0.0, 0.0, 0.0}), 2.0);
        definePopulationInCircleNoOverlaps(new Pair("sphere_runtumble", 120), new Pair(world_x / 2, new Double[]{0.0, 0.0, 0.0}), 2.0);
        //defineCellAtPosition("sphere", new double[]{20, 0.0, 0.0});
        //defineCellAtPosition("sphere", new double[]{-3.4, 0.0, 0.0}, "c1");
        /*definePopulation("sphere_walk", 10);
        definePopulation("sphere_runtumble", 10);
        definePopulation("capsule_x", 10);
        definePopulation("capsule_z", 10);*/
        //definePopulation("chain_x", 10);

       // definePopulation("species_e", 10);
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, world_z/3});
        //defineCellAtPosition("species_c", new double[]{(world_x/2) - 15, 0.0, -world_z/3});
        // define the cell populations

     /*   Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 25);
        camera.setFrameRate(20);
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

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
        }


        if(x == 1)
            if(getCell("c1") != null)
                getCell("c1").getGeometry().applyForce(new double[]{0.0, 0.0, 600});


    }

    public void poststep(){
        drawer.refresh();
    }

}
