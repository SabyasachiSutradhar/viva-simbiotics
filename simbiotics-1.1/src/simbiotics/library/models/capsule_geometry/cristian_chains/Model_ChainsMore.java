/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.capsule_geometry.cristian_chains;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.AngularBonds;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.SimplePhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model_ChainsMore extends Model {
    public static void main(String[] args){
        initialise(Model_ChainsMore.class);
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.0001);
        //Constants.defineConstant("SPRING_OFFSET", 0.5);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 40, 100 );

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new SimplePhysics(new Collisions(), new AngularBonds(), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), new Sphere(1.0)));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.0)));

        defineCells();

        // define the cell populations

    }

    int number = 1;

    public void defineCells(){
        for(int n = 0; n < number; n++){
            double[] position = Maths.get3DPosition(new double[]{45, 2, 45});
            double[] position_1 = position.clone();
            position_1[0] -= 1;
            double[] position_2 = position.clone();
            position_2[0] += 1;
            double[] position_3 = position.clone();
            position_3[1] += 1;
            position_3[2] += 2;
            double[] position_4 = position.clone();
            position_4[0] += 1;
            position_4[2] += 3;
            double[] position_5 = position.clone();
            position_5[0] += 1;
            position_5[2] += 4;
            defineCellAtPosition("species_a", position, "c"+n+"_"+n);
            defineCellAtPosition("species_b", position_1, "c"+n+"_"+(n+1));
            defineCellAtPosition("species_b", position_2, "c"+n+"_"+(n+2));
            defineCellAtPosition("species_b", position_3, "c"+n+"_"+(n+3));
            defineCellAtPosition("species_b", position_4, "c"+n+"_"+(n+4));
            defineCellAtPosition("species_b", position_5, "c"+n+"_"+(n+5));
        }
    }

    int x = 0;
    double time_step_sqrt = Math.sqrt(Constants.get("TIME_STEP"));
    public void prestep(){
        if(x++ == 0)
            createBonds();


       // Geometry k = getCell("k").getGeometry();
       // double[] random_force = randomNoise(0.1 / time_step_sqrt, 3);
       // k.applyForce(random_force);
    }

    public void createBonds(){
        for(int n = 0; n < number; n++){
            Geometry g1 = getCell("c"+n+"_"+n).getGeometry();
            Geometry g2 = getCell("c"+n+"_"+(n+1)).getGeometry();
            Geometry g3 = getCell("c"+n+"_"+(n+2)).getGeometry();
            Geometry g4 = getCell("c"+n+"_"+(n+3)).getGeometry();
            Geometry g5 = getCell("c"+n+"_"+(n+4)).getGeometry();
            Geometry g6 = getCell("c"+n+"_"+(n+5)).getGeometry();

            PhysicalBond bond_12 = new PhysicalBond(g1, g2, new SpringMechanism(10));
            g1.addPhysicalBond(bond_12);
            g2.addPhysicalBond(bond_12);

            PhysicalBond bond_23 = new PhysicalBond(g2, g3, new SpringMechanism(10));
            g2.addPhysicalBond(bond_23);
            g3.addPhysicalBond(bond_23);

            PhysicalBond bond_34 = new PhysicalBond(g3, g4, new SpringMechanism(10));
            g3.addPhysicalBond(bond_34);
            g4.addPhysicalBond(bond_34);

            PhysicalBond bond_45 = new PhysicalBond(g4, g5, new SpringMechanism(10));
            g4.addPhysicalBond(bond_45);
            g5.addPhysicalBond(bond_45);

            PhysicalBond bond_56 = new PhysicalBond(g5, g6, new SpringMechanism(10));
            g5.addPhysicalBond(bond_56);
            g6.addPhysicalBond(bond_56);
        }
    }
}
