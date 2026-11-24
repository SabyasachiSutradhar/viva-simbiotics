package simbiotics.library.models.other;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1_Aggregation3 extends Model {
    public static void main(String[] args){
        initialise(Model1_Aggregation3.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(1));

        defineChemicalSpecies(new Chemical("IPTG", 10, 0.1));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(60, 55)));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), new SpringMechanism(100, 90)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "cell_adhesion", "aggregate_b");

        defineMorphology(new CoccusMorphology(), "my_sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "my_sphere", "aggregate_a"));
       // defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), new Sphere(1.5), "aggregate_b"));

        // define the cell populations
        //definePopulation("species_a", 100);
        //definePopulation("species_b", 100);

        //defineInitialCondition(new InitialChemicalConcentration("IPTG", 100, Maths.generateEmpty3DVector()), "initial_concentration");
        //defineInitialCondition(new InitialPopulationFromImage("species_a", "/home/jonny/project/biofilm/gui/geometry_image.csv"), "initial_population_image");
        defineInitialCondition(new InitialPopulation("species_a", 100), "initial_population");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("/home/jonny/project/biofilm/gui/1_aggregation.json");
        }
    }
}
