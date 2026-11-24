package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.general.CellularTrigger;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.links.triggers.actions.aChangeColour;
import simbiotics.library.links.triggers.actions.aNewBehaviour;
import simbiotics.library.links.triggers.actions.aRemoveBehaviour;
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
 *
 * [Model12_Triggers]
 *
 */
public class Model12_Triggers extends Model {
    public static void main(String[] args){
        initialise(Model12_Triggers.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(80, 20, 80);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction", new Pair("adhesin", "adhesin"), new SpringMechanism(40, 30)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction_with_surface", new Pair("adhesin", "environmental_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin"), "cell_adhesion", "aggregate");

        // define the cell growth modules
        ConstantGrowth growth = new ConstantGrowth(0.02);
        growth.inheritance_probability = 0.0;
        defineCellBehaviour(growth, "growth");

        defineAction(new aNewBehaviour("growth"), "add_growth");
        defineAction(new aChangeColour(255, 0, 0, 150), "change_colour");
        defineAction(new aRemoveBehaviour("growth"), "remove_growth");
        defineAction(new aChangeColour(0, 0, 255, 150), "change_colour_again");

        CellularTrigger trigger = new CellularTrigger();
        trigger.conditions = "age > 50";
        trigger.actions = "add_growth AND change_colour";
        trigger.inheritance_probability = 0.0;
        defineCellBehaviour(trigger, "trigger_growth");

        CellularTrigger trigger2 = new CellularTrigger();
        trigger2.conditions = "age > 80";
        trigger2.actions = "remove_growth AND change_colour_again";
        defineCellBehaviour(trigger2, "trigger_stop");

        defineCellBehaviour(new Mitosis(), "mitosis");
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species", new Color(70, 220, 15, 175), "sphere", "trigger_growth", "trigger_stop", "mitosis"));

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species", 25));
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
