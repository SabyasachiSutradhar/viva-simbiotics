package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.metabolism._testing.ConstantCapsularGrowth;
import simbiotics.library.morphologies.BacillusMorphology;
import simbiotics.library.initial_conditions.InitialCellPosition;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model0_Rods extends Model {
    public static void main(String[] args){
        initialise(Model0_Rods.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // CELL BODY
        BacillusMorphology rod_body = new BacillusMorphology();
        rod_body.addToBody("sphere", new Double[]{0.0, 0.0, 0.0}, true);
        rod_body.addToBody("sphere", new Double[]{2.0, 0.0, 0.0});
        defineMorphology(rod_body, "capsular");


        // GROWTH
        ConstantCapsularGrowth growth = new ConstantCapsularGrowth(0.08, 2.0);
        defineCellBehaviour(growth, "growth");

        // define the cell species
        defineCellSpecies(new CellSpecies("rod_species", new Color(119, 140, 220, 255), "capsular", "growth"));

        //defineInitialCondition(new InitialPopulation("rod_species", 10), "initial_population");
        defineInitialCondition(new InitialCellPosition("rod_species", new double[]{1.0, 1.0, 1.0}), "initial_cell_position");

    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("/home/jonny/project/biofilm/gui/1_aggregation.json");
        }
    }
}
