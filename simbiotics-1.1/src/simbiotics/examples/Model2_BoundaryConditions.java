package simbiotics.examples;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model2_BoundaryConditions extends Model {
    public static void main(String[] args){
        initialise(Model2_BoundaryConditions.class);
    }

    public void build() {

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion());

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 90)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction4", new Pair("adhesin_a", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "cell_adhesion", "aggregate_b");

        // define morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere", "aggregate_b"));

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species_a", 500), "initial_a");
        defineInitialCondition(new InitialPopulation("species_b", 500), "initial_b");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
