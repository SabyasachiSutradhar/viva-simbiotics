/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.motility._testing.CellEngine;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.physics.forces.AngularBonds;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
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
public class Model_ChainsBasicManyCells2DMotility extends Model {
    public static void main(String[] args){
        initialise(Model_ChainsBasicManyCells2DMotility.class);
    }

    double world_x = 300;
    double world_y = 100;
    double world_z = 150;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.1);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);
       // defineBoundary(Axis.X, new CyclicalBoundary());
       // defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new AngularBonds(1.5), new Interactions(), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new ModularCollisions());

        // define the cell species
        ChainedMorphology cell_body = new ChainedMorphology();
        cell_body.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 1.0});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 1.0});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 1.0});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 1.2});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 1.4});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 1.6});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 1.8});
        cell_body.addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 2.0});
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), cell_body));

        ChainedMorphology cell_body2 = new ChainedMorphology();
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 1.0});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 1.0});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 1.0});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 1.5});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{5.5, 0.0, 2.5});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 3.5});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{6.5, 0.0, 5.0});
        cell_body2.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 5.5});

        ChainedMorphology cell_body3 = new ChainedMorphology();
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.0}, true);
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});
        cell_body3.addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 0.1});


        ChainedMorphology cell_body4 = new ChainedMorphology();
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{9.0, 0.0, 0.0}, true);
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{8.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{7.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{6.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{5.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{4.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{3.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{2.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{1.0, 0.0, 0.0});
        cell_body4.addGeometry(new Sphere(1.0), new Double[]{0.0, 0.0, 0.1});

        CellEngine engine = new CellEngine();
        engine.distributed = false;
        engine.engine_force = 0.25;
        engine.p_change_direction = 0.0;
        defineCellBehaviour(engine, "engine");

        defineCellSpecies(new CellSpecies("species_b", new Color(70, 220, 15, 175), cell_body2, "engine"));
        defineCellSpecies(new CellSpecies("species_c", new Color(70, 220, 15, 175), cell_body3, "engine"));
        defineCellSpecies(new CellSpecies("species_d", new Color(70, 220, 15, 175), cell_body4, "engine"));

        //defineCells("species_c");
        defineCellAtPosition("species_c", new double[]{(world_x / 2) - 15, 0.0, 0.0});
        defineCellAtPosition("species_c", new double[]{(world_x / 2) - 15, 0.0, world_z / 3});
        defineCellAtPosition("species_c", new double[]{(world_x / 2) - 15, 0.0, -world_z / 3});
        //definePopulationInCircle(new Pair("species_b", 20), new Pair(90.0, new double[]{0.0, 0.0, 0.0}));
        // define the cell populations

        Camera camera = new Camera("/home/jonny/desktop/dental_study/swimming.avi", 300);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");

    }

    public void defineCells(String cell_species){
        double spacer = 15;
        int n = 0;
        for(double v_x = (-world_x/2) + spacer; v_x < (world_x/2) - spacer; v_x += spacer){
            for(double v_z = (-world_z / 2) + spacer; v_z < (world_z / 2) - spacer; v_z += spacer){
                defineCellAtPosition(n++ % 2 == 0 ? "species_c" : "species_d", new double[]{v_x, 0, v_z}, "i");
            }
        }
    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(40000);
        }

    }

}
