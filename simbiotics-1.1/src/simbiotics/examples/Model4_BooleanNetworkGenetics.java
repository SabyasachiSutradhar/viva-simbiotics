package simbiotics.examples;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.State;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.general.CellularTrigger;
import simbiotics.library.behaviour.grn.systems.BooleanGRN;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.exporters.sampler.samples.CellularState;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.links.triggers.actions.aChangeColour;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.utils.logic.operators.BooleanOperator;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model4_BooleanNetworkGenetics extends Model {
    public static void main(String[] args){
        initialise(Model4_BooleanNetworkGenetics.class);
    }

    public void build() {
        defineWorldSize(100, 50, 50);
        definePhysics(new StandardPhysics(new Gravity(0.5), new Brownian(2), new Friction(2)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());

        State gene_a = new State("GENE_A");
        State gene_b = new State("GENE_B");
        State gene_c = new State("GENE_C");
        defineState(gene_a);
        defineState(gene_b);
        defineState(gene_c);
        States states = new States("states");
        states.add(gene_a);
        states.add(gene_b);
        states.add(gene_c);

        BooleanGRN grn = new BooleanGRN(1, states);
        grn.addEffector("GENE_A", "INHIBITS", "GENE_C");
        grn.addEffector("GENE_A", "ACTIVATES", "GENE_A");
        grn.addEffector("GENE_B", "ACTIVATES", "GENE_A", BooleanOperator.OR);
        grn.addEffector("GENE_C", "ACTIVATES", "GENE_A");
        grn.addEffector("GENE_C", "ACTIVATES", "GENE_B");

        defineMorphology(new CoccusMorphology(0.5), "sphere");

        defineAction(new aChangeColour(200, 0, 0, 200), "turn_red");
        defineAction(new aChangeColour(0, 200, 0, 200), "turn_green");

        CellularTrigger trigger = new CellularTrigger();
        trigger.conditions = "GENE_A == true";
        trigger.actions = "turn_red";
        trigger.one_shot = false;

        CellularTrigger trigger2 = new CellularTrigger();
        trigger2.conditions = "GENE_B == false";
        trigger2.actions = "turn_green";
        trigger2.one_shot = false;

        defineCellBehaviour(trigger, "trigger");
        defineCellBehaviour(trigger2, "trigger2");
        defineCellBehaviour(grn, "boolean_grn");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), states, "sphere", "boolean_grn", "trigger", "trigger2"));
        defineCellSpecies(new CellSpecies("species_b", new Color(72, 59, 216, 175), "sphere"));
        defineCellAtPosition("species_a", Maths.generateEmpty3DVector(), "c1");

        defineInitialCondition(new InitialPopulation("species_a", 50), "initial_species_a");
       // defineInitialCondition(new InitialPopulation("species_b", 50), "initial_species_b");
        Sampler sampler = new Sampler(1);
        sampler.addSample(new AverageCellularState("GENE_A"));
        sampler.addSample(new AverageCellularState("GENE_B"));
        sampler.addSample(new AverageCellularState("GENE_C"));
        defineExporter(sampler, "gene_data");

        Sampler sampler2 = new Sampler(1);
        sampler2.addSample(new CellularState("GENE_A", "c1"));
        sampler2.addSample(new CellularState("GENE_B", "c1"));
        sampler2.addSample(new CellularState("GENE_C", "c1"));
       // defineExporter(sampler2, "single_cell_gene_data");


    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
