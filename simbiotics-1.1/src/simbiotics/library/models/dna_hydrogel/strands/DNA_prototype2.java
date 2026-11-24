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
public class DNA_prototype2 extends Model {
    public static void main(String[] args){
        initialise(DNA_prototype2.class);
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
        defineCellSpecies(new CellSpecies("e", new Color(220, 214, 215, 255), sphere));
        defineCellSpecies(new CellSpecies("i", new Color(100, 100, 100, 255), sphere));


        // A1
        ChainedMorphology a1_body = new ChainedMorphology();
        a1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        a1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 1.0});
        a1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 2.0});
        a1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 3.0});

        // A2
        ChainedMorphology a2_body = new ChainedMorphology();
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 1.0});
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 2.0});
        a2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 3.0});

        // B1
        ChainedMorphology b1_body = new ChainedMorphology();
        b1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        b1_body.addGeometry(sphere, new Double[]{-1.0, 0.0, 0.0});
        b1_body.addGeometry(sphere, new Double[]{-2.0, 0.0, 0.0});
        b1_body.addGeometry(sphere, new Double[]{-3.0, 0.0, 0.0});

        // B2
        ChainedMorphology b2_body = new ChainedMorphology();
        b2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        b2_body.addGeometry(sphere, new Double[]{-1.0, 0.0, 0.0});
        b2_body.addGeometry(sphere, new Double[]{-2.0, 0.0, 0.0});
        b2_body.addGeometry(sphere, new Double[]{-3.0, 0.0, 0.0});

        // c1
        ChainedMorphology c1_body = new ChainedMorphology();
        c1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        c1_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});
        c1_body.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});
        c1_body.addGeometry(sphere, new Double[]{3.0, 0.0, 0.0});

        // C2
        ChainedMorphology c2_body = new ChainedMorphology();
        c2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        c2_body.addGeometry(sphere, new Double[]{1.0, 0.0, 0.0});
        c2_body.addGeometry(sphere, new Double[]{2.0, 0.0, 0.0});
        c2_body.addGeometry(sphere, new Double[]{3.0, 0.0, 0.0});

        // D1
        ChainedMorphology d1_body = new ChainedMorphology();
        d1_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        d1_body.addGeometry(sphere, new Double[]{0.0, 0.0, -1.0});
        d1_body.addGeometry(sphere, new Double[]{0.0, 0.0, -2.0});
        d1_body.addGeometry(sphere, new Double[]{0.0, 0.0, -3.0});

        // D2
        ChainedMorphology d2_body = new ChainedMorphology();
        d2_body.addGeometry(sphere, new Double[]{0.0, 0.0, 0.0}, true);
        d2_body.addGeometry(sphere, new Double[]{0.0, 0.0, -1.0});
        d2_body.addGeometry(sphere, new Double[]{0.0, 0.0, -2.0});
        d2_body.addGeometry(sphere, new Double[]{0.0, 0.0, -3.0});


        defineCellSpecies(new CellSpecies("A1", new Color(125, 208, 220, 255), a1_body));
        defineCellSpecies(new CellSpecies("A2", new Color(92, 211, 220, 255), a2_body));
        defineCellSpecies(new CellSpecies("B1", new Color(158, 220, 93, 255), b1_body));
        defineCellSpecies(new CellSpecies("B2", new Color(167, 220, 84, 255), b2_body));
        defineCellSpecies(new CellSpecies("C1", new Color(220, 122, 134, 255), c1_body));
        defineCellSpecies(new CellSpecies("C2", new Color(220, 77, 87, 255), c2_body));
        defineCellSpecies(new CellSpecies("D1", new Color(169, 123, 220, 255), d1_body));
        defineCellSpecies(new CellSpecies("D2", new Color(155, 96, 220, 255), d2_body));

        defineStrands();
    }

    double num_of_As = 1;
    double num_of_Bs = 1;
    double num_of_Cs = 1;
    double num_of_Ds = 1;

    int x = 0;
    public void prestep(){
        if(x++ == 0){
            World.pause(0);
            attachStrands();
        }
    }




    //////////////////////////////////////////////////
    /////       Defining                //////////////
    //////////////////////////////////////////////////

    public void defineStrands(){
        defineStrand1();
        defineStrand2();
        defineStrand3();
        defineStrand4();
    }



    public void defineStrand1(){
        double[] position = Maths.generateEmpty3DVector();
        position = Matrix.add(position, new double[]{-2.0, 0.0, 2.0});
        for(int i = 0; i < num_of_As; i++){
            defineCellAtPosition("B1", Matrix.add(position, new double[]{-1.0, 0.0, 0.0}), "Ab_"+i);
            defineCellAtPosition("A2", Matrix.add(position, new double[]{0.0, 0.0, 1.0}), "Aa_"+i);
            defineCellAtPosition("i", position, "Ai_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{-5.0, 0.0, 0.0}), "Ae1_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{0.0, 0.0, 5.0}), "Ae2_"+i);
        }
    }

    public void defineStrand2(){
        double[] position = Maths.generateEmpty3DVector();
        position = Matrix.add(position, new double[]{2.0, 0.0, 2.0});
        for(int i = 0; i < num_of_Bs; i++){
            defineCellAtPosition("A1", Matrix.add(position, new double[]{0.0, 0.0, 1.0}), "Ba_"+i);
            defineCellAtPosition("C2", Matrix.add(position, new double[]{1.0, 0.0, 0.0}), "Bc_"+i);
            defineCellAtPosition("i", position, "Bi_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{0.0, 0.0, 5.0}), "Be1_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{5.0, 0.0, 0.0}), "Be2_"+i);
        }
    }

    public void defineStrand3(){
        double[] position = Maths.generateEmpty3DVector();
        position = Matrix.add(position, new double[]{-2.0, 0.0, -2.0});
        for(int i = 0; i < num_of_Cs; i++){
            defineCellAtPosition("D1", Matrix.add(position, new double[]{0.0, 0.0, -1.0}), "Cd_"+i);
            defineCellAtPosition("B2", Matrix.add(position, new double[]{-1.0, 0.0, 0.0}), "Cb_"+i);
            defineCellAtPosition("i", position, "Ci_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{0.0, 0.0, -5.0}), "Ce1_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{-5.0, 0.0, 0.0}), "Ce2_"+i);
        }
    }

    public void defineStrand4(){
        double[] position = Maths.generateEmpty3DVector();
        position = Matrix.add(position, new double[]{2.0, 0.0, -2.0});
        for(int i = 0; i < num_of_Ds; i++){
            defineCellAtPosition("C1", Matrix.add(position, new double[]{1.0, 0.0, 0.0}), "Dc_"+i);
            defineCellAtPosition("D2", Matrix.add(position, new double[]{0.0, 0.0, -1.0}), "Dd_"+i);
            defineCellAtPosition("i", position, "Di_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{5.0, 0.0, 0.0}), "De1_"+i);
            defineCellAtPosition("e", Matrix.add(position, new double[]{0.0, 0.0, -5.0}), "De2_"+i);
        }
    }




    //////////////////////////////////////////////////
    /////       Attaching               //////////////
    //////////////////////////////////////////////////

    public void attachStrands(){
        attachStrand1();
        attachStrand2();
        attachStrand3();
        attachStrand4();
    }

    public void attachStrand1(){
        for(int n = 0; n < num_of_As; n++){
            Geometry a1_start = getCell("Ab_"+n).getFullBody().get(0);
            Geometry a1_end = getCell("Ab_"+n).getFullBody().get(3);
            Geometry a2_start = getCell("Aa_"+n).getFullBody().get(0);
            Geometry a2_end = getCell("Aa_"+n).getFullBody().get(3);
            Geometry e1 = getCell("Ae1_"+n).getGeometry();
            Geometry e2 = getCell("Ae2_"+n).getGeometry();
            Geometry i = getCell("Ai_"+n).getGeometry();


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

    public void attachStrand2(){
        for(int n = 0; n < num_of_Bs; n++){
            Geometry a1_start = getCell("Ba_"+n).getFullBody().get(0);
            Geometry a1_end = getCell("Ba_"+n).getFullBody().get(3);
            Geometry a2_start = getCell("Bc_"+n).getFullBody().get(0);
            Geometry a2_end = getCell("Bc_"+n).getFullBody().get(3);
            Geometry e1 = getCell("Be1_" + n).getGeometry();
            Geometry e2 = getCell("Be2_" + n).getGeometry();
            Geometry i = getCell("Bi_"+n).getGeometry();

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

    public void attachStrand3(){
        for(int n = 0; n < num_of_Cs; n++){
            Geometry a1_start = getCell("Cd_"+n).getFullBody().get(0);
            Geometry a1_end = getCell("Cd_"+n).getFullBody().get(3);
            Geometry a2_start = getCell("Cb_"+n).getFullBody().get(0);
            Geometry a2_end = getCell("Cb_"+n).getFullBody().get(3);
            Geometry e1 = getCell("Ce1_"+n).getGeometry();
            Geometry e2 = getCell("Ce2_"+n).getGeometry();
            Geometry i = getCell("Ci_"+n).getGeometry();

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

    public void attachStrand4(){
        for(int n = 0; n < num_of_Ds; n++){
            Geometry a1_start = getCell("Dc_"+n).getFullBody().get(0);
            Geometry a1_end = getCell("Dc_"+n).getFullBody().get(3);
            Geometry a2_start = getCell("Dd_"+n).getFullBody().get(0);
            Geometry a2_end = getCell("Dd_"+n).getFullBody().get(3);
            Geometry e1 = getCell("De1_"+n).getGeometry();
            Geometry e2 = getCell("De2_"+n).getGeometry();
            Geometry i = getCell("Di_"+n).getGeometry();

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
