package simbiotics.examples.casestudies.coaggregation;

import simbiotics.core.objects.BindingSite;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.plugs.base.SpringMechanism;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Study_Coaggregation extends Model {
    public static void main(String[] args){
        initialise(Study_Coaggregation.class);
    }

    public void build(){

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver, force components, and the laws dictating geometry collisions
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));
        defineCollisions(new StandardCollisions());

        // define the diffusion solver
        defineDiffusion(new StandardDiffusion(1));

        // define chemicals species
        defineChemicalSpecies(new Chemical("IPTG", 10, 0.1));

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        defineInteractionMechanism(new SpringMechanism(40, 30), "mechanism_1");
        defineInteractionMechanism(new SpringMechanism(40, 30), "mechanism_2");
        defineInteractionMechanism(new SpringMechanism(40, 30), "mechanism_3");

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), "mechanism_1"));
        defineInteraction(new SpecificInteraction("interaction2", new Pair("adhesin_a", "adhesin_b"), "mechanism_2"));
        defineInteraction(new SpecificInteraction("interaction3", new Pair("adhesin_b", "adhesin_b"), "mechanism_3"));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "cell_adhesion", "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "cell_adhesion", "aggregate_b");

        // define a cellular morphology
        defineMorphology(new CoccusMorphology(0.5), "sphere");

        // define the cell species
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "aggregate_a"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere", "aggregate_b"));

        // define the initial cell populations
        //defineInitialCondition(new InitialPopulationFromImage("species_a", "results/geometry_image.csv"), "initial_population_image");
        defineInitialCondition(new InitialPopulation("species_a", 1000), "initial_population");

        // define a povray exporter
       // defineExporter(new POVRayExporter(1.0), "povray_data.csv");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
