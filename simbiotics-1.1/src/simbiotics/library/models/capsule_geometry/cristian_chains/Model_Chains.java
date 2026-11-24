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
import simbiotics.core.model.World;
import simbiotics.library.physics.forces.*;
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
public class Model_Chains extends Model {
    public static void main(String[] args){
        initialise(Model_Chains.class);
    }

    public void build() {

        Constants.defineConstant("TIME_STEP", 0.01);
        //Constants.defineConstant("SPRING_OFFSET", 0.5);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 40, 100);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new SimplePhysics(new AngularBonds(), new Friction(0)));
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
            position_2[0] -= 1;
            position_2[2] -= 1;
            defineCellAtPosition("species_a", position, "i"+n);
            defineCellAtPosition("species_b", position_1, "j"+n);
            defineCellAtPosition("species_a", position_2, "k"+n);
        }
    }

    int x = 0;
    double time_step_sqrt = Math.sqrt(Constants.get("TIME_STEP"));
    public void prestep(){
        if(x++ == 0){
            createBonds();
        }
        if(x == 1){
            World.pause(7500);
        }

       // Geometry k = getCell("k").getGeometry();
       // double[] random_force = randomNoise(0.1 / time_step_sqrt, 3);
       // k.applyForce(random_force);
    }

    public void createBonds(){
        for(int n = 0; n < number; n++){
            Geometry i = getCell("i"+n).getGeometry();
            Geometry j = getCell("j"+n).getGeometry();
            Geometry k = getCell("k"+n).getGeometry();

            PhysicalBond bond_ij = new PhysicalBond(i, j, new SpringMechanism(5));
            i.addPhysicalBond(bond_ij);
            j.addPhysicalBond(bond_ij);

            PhysicalBond bond_jk = new PhysicalBond(j, k, new SpringMechanism(5));
            j.addPhysicalBond(bond_jk);
            k.addPhysicalBond(bond_jk);
        }
    }
}
