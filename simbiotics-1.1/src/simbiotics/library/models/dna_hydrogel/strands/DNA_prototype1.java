/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.dna_hydrogel.strands;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.core.model.World;
import simbiotics.library.morphologies.ChainedMorphology;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.model.Model;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class DNA_prototype1 extends Model {
    public static void main(String[] args){
        initialise(DNA_prototype1.class);
    }

    double world_x = 300;
    double world_y = 50;
    double world_z = 300;

    public void build(){

        Constants.defineConstant("TIME_STEP", 0.01);
        Constants.defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        Constants.defineConstant("SPRING_OFFSET", 0.0);
        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 50.0);
        Constants.defineConstant("SPAWN_BOUNDARY_MARGIN", 30.0);
        SimbioticsConfig.verlet_update = 10;

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new CollisionsComplete(), new AngularBonds(1.5), new Brownian(0.1), new Interactions(), new Friction(1)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        Sphere sphere = new Sphere(1.0);
        ChainedMorphology a1_body = new ChainedMorphology();
        a1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        a1_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});
        a1_body.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});
        a1_body.addGeometry(sphere, new Double[]{3.0, 0.0, 0.0});

        ChainedMorphology a2_body = new ChainedMorphology();
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 1.0});
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 2.0});
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 3.0});

        defineCellSpecies(new CellSpecies("a1", new Color(125, 147, 220, 255), a1_body));
        defineCellSpecies(new CellSpecies("a2", new Color(84, 123, 220, 255), a2_body));
        defineCellSpecies(new CellSpecies("e", new Color(201, 220, 196, 255), sphere));
        defineCellSpecies(new CellSpecies("i", new Color(211, 184, 220, 255), sphere));



        ChainedMorphology b1_body = new ChainedMorphology();
        b1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        b1_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});
        b1_body.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});
        b1_body.addGeometry(sphere, new Double[]{3.0, 0.0, 0.0});


        ChainedMorphology b2_body = new ChainedMorphology();
        b2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        b2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 1.0});
        b2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 2.0});
        b2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 3.0});


        defineStrand1();
       // definePopulationInCircleNoOverlaps(new Pair("chain_swimmer", 15), new Pair(world_x/3, new Double[]{0.0, 0.0, 0.0}), 11.0);
    }

    double num_of_As = 10;
    public void defineStrand1(){
        double population_size = 1;
        double[] position = Maths.generateEmpty3DVector();
        for(int i = 0; i < population_size; i++){
            defineCellAtPosition("a1", Matrix.add(position, new double[]{1.0, 0.0, 0.0}), "a1");
            defineCellAtPosition("a2", Matrix.add(position, new double[]{0.0, 0.0, 1.0}), "a2");
            defineCellAtPosition("i", position, "i");
            defineCellAtPosition("e", Matrix.add(position, new double[]{5.0, 0.0, 0.0}), "e1");
            defineCellAtPosition("e", Matrix.add(position, new double[]{0.0, 0.0, 5.0}), "e2");
        }
    }

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(5000);

            System.out.println(World.getInstance().tracked_cells.size());
            Geometry a1_start = getCell("a1").getFullBody().get(0);
            Geometry a1_end = getCell("a1").getFullBody().get(3);
            Geometry a2_start = getCell("a2").getFullBody().get(0);
            Geometry a2_end = getCell("a2").getFullBody().get(3);
            Geometry e1 = getCell("e1").getGeometry();
            Geometry e2 = getCell("e2").getGeometry();
            Geometry i = getCell("i").getGeometry();

            PhysicalBond a1_start_i = new PhysicalBond(a1_start, i, new SpringMechanism(20));
            a1_start.addPhysicalBond(a1_start_i);
            i.addPhysicalBond(a1_start_i);

            PhysicalBond a2_start_i = new PhysicalBond(a2_start, i, new SpringMechanism(20));
            a2_start.addPhysicalBond(a2_start_i);
            i.addPhysicalBond(a2_start_i);

            PhysicalBond a1_end_e1 = new PhysicalBond(a1_end, e1, new SpringMechanism(20));
            a1_end.addPhysicalBond(a1_end_e1);
            e1.addPhysicalBond(a1_end_e1);

            PhysicalBond a2_end_e2 = new PhysicalBond(a2_end, e2, new SpringMechanism(20));
            a2_end.addPhysicalBond(a2_end_e2);
            e2.addPhysicalBond(a2_end_e2);
        }

    }
}
