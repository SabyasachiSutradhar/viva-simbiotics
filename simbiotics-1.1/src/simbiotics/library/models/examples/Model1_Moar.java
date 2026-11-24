/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1_Moar extends Model {
    public static void main(String[] args){
        initialise(Model1_Moar.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 20, 20);

        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Y, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new CollisionsCapsular(),  new Interactions(), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");
        defineMorphology(new BacillusMorphology(1.0), "bacillus");
        defineCellSpecies(new CellSpecies("my_species", Color.YELLOW, "bacillus", "run_tumble"));

        defineInitialCondition(new InitialPopulation("my_species", 100));


    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            //for(iCell cell : World.getInstance().getCellList())
            // cell.getGeometry().setIntracellularQuantity("S1", 100);
            this.saveToJSON("/home/jonny/project/biofilm/models/rods.json");
        }
    }
}
