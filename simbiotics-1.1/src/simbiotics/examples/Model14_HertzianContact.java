package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.structures.Pair;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model14_HertzianContact extends Model {
    public static void main(String[] args){
        initialise(Model14_HertzianContact.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(50, 1, 50);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Friction(2), new CollisionsHertzian()));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new ConstantGrowth(0.1, 0.002), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the cell species
        defineMorphology(new CoccusMorphology(0.5), "small_cocci");
        defineMorphology(new CoccusMorphology(0.5), "large_cocci");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "small_cocci", "growth", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "large_cocci", "growth", "mitosis"));

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species_a", 100), "pop1");
        defineInitialCondition(new InitialPopulation("species_b", 100), "pop2");

       // defineDrawer(new NeighbourLineDrawer());
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
