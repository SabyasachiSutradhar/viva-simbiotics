/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.motility._testing.RunTumbleProportionalNeighbours;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.PhysicalBondsRigid;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1c_RigidPopulationBasic extends Model {
    public static void main(String[] args){
        initialise(Model1c_RigidPopulationBasic.class);
    }

    public void build() {

        //Constants.defineConstant("SPRING_OFFSET", 0.5);
        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(100, 40, 100 );

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        //definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
        definePhysics(new StandardPhysics(new Collisions(), new PhysicalBondsRigid(), new Friction(2)));
       // definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new PhysicalBondsRigid(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        RunTumbleProportionalNeighbours run_tumble = new RunTumbleProportionalNeighbours(0.35, 0.25);
        run_tumble.setRunForce(1);
        defineCellBehaviour(run_tumble, "run_tumble");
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
            position_2[0] += 0.5;
            position_2[1] += 0.5;
            defineCellAtPosition("species_a", position, "i"+n);
            defineCellAtPosition("species_b", position_1, "j"+n);
            defineCellAtPosition("species_a", position_2, "k"+n);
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
            Geometry i = getCell("i"+n).getBody().getParentGeometry();
            Geometry j = getCell("j"+n).getBody().getParentGeometry();
            Geometry k = getCell("k"+n).getBody().getParentGeometry();

            PhysicalBond bond_ij = new PhysicalBond(i, j, new SpringMechanism(10));
            i.addPhysicalBond(bond_ij);
            j.addPhysicalBond(bond_ij);

            PhysicalBond bond_ik = new PhysicalBond(i, k, new SpringMechanism(10));
            i.addPhysicalBond(bond_ik);
            k.addPhysicalBond(bond_ik);
        }
    }
}
