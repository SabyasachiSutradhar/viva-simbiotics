package simbiotics.examples;

import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialChemicalQuantity;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model16_Gillespie extends Model {
    public static void main(String[] args){
        initialise(Model16_Gillespie.class);
    }

    public void build() {


        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 20, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Brownian(0.5), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(2));

        defineChemicalSpecies(new Chemical("S1", 1, 0.01));
        defineChemicalSpecies(new Chemical("S2", 1, 0.01));
        defineChemicalSpecies(new Chemical("S3", 1, 0.01));
        defineChemicalSpecies(new Chemical("S4", 1, 0.01));
        defineChemicalSpecies(new Chemical("S5", 1, 0.01));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell behaviour module which implements cell-adhesin functionality
        GillespieReactions reactions = new GillespieReactions();
        reactions.addSpecies("S1");
        reactions.addSpecies("S2");
        reactions.addSpecies("S3");
        reactions.addSpecies("S4");
        reactions.addSpecies("S5");

        ComplexReaction create_S2 = new ComplexReaction("create_S2", 0.1);
        create_S2.addProduct("S2", 1);
        ComplexReaction create_S3 = new ComplexReaction("create_S3", 0.1);
        create_S3.addReactant("S1", 1);
        create_S3.addReactant("S2", 1);
        create_S3.addProduct("S3", 1);
        ComplexReaction create_S4 = new ComplexReaction("create_S4", 0.025);
        create_S3.addReactant("S3", 1);
        create_S4.addReactant("S5", 1);
        create_S4.addProduct("S4", 1);
        ComplexReaction degrade_S1 = new ComplexReaction("degrade_S1", 0.1);
        degrade_S1.addReactant("S1", 1);
        ComplexReaction degrade_S2 = new ComplexReaction("degrade_S2", 0.01);
        degrade_S2.addReactant("S2", 1);
        ComplexReaction degrade_S3 = new ComplexReaction("degrade_S3", 0.01);
        degrade_S3.addReactant("S3", 1);
        ComplexReaction degrade_S4 = new ComplexReaction("degrade_S4", 0.05);
        degrade_S4.addReactant("S4", 1);
        ComplexReaction degrade_S5 = new ComplexReaction("degrade_S5", 0.002);
        degrade_S5.addReactant("S5", 1);

        reactions.addReaction(create_S2);
        reactions.addReaction(create_S3);
        reactions.addReaction(create_S4);
        reactions.addReaction(degrade_S1);
        reactions.addReaction(degrade_S2);
        reactions.addReaction(degrade_S3);
        reactions.addReaction(degrade_S4);
        reactions.addReaction(degrade_S5);

        defineCellBehaviour(reactions, "reactions");

        States states = new States();
        states.add(new Species("S1", "chemical", 0));
        states.add(new Species("S2", "chemical", 100));
        states.add(new Species("S3", "chemical", 0));
        states.add(new Species("S4", "chemical", 0));
        states.add(new Species("S5", "chemical", 0));

        // membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("S1", "active", 1);
        membrane.addSubstanceTransport("S4", "active", -1);
        membrane.addSubstanceTransport("S5", "active", 1);
        defineCellBehaviour(membrane, "membrane");


        // define the cell species
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "reactions", "membrane"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define chemical input to system
       // defineChemicalInterface(new ChemicalSource(new double[]{9, 0, 0}, new Flux("D", 100)), "d_input");

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species_a", 100), "initial1");
        defineInitialCondition(new InitialPopulation("species_b", 10), "initial2");

        Sampler sample_exporter = new Sampler(1);
        sample_exporter.addSample(new WorldTime(), "time");
        sample_exporter.addSample(new TotalChemicalQuantity("S1"), "S1_total");
        sample_exporter.addSample(new TotalChemicalQuantity("S2"), "S2_total");
        sample_exporter.addSample(new TotalChemicalQuantity("S3"), "S3_total");
        sample_exporter.addSample(new TotalChemicalQuantity("S4"), "S4_total");
        sample_exporter.addSample(new TotalChemicalQuantity("S5"), "S5_total");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S3"), "S3_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S4"), "S4_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S5"), "S5_intra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("S1"), "S1_extra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("S2"), "S2_extra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("S3"), "S3_extra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("S4"), "S4_extra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("S5"), "S5_extra");
        sample_exporter.addSample(new AverageCellularState("S1"), "S1_state");
        sample_exporter.addSample(new AverageCellularState("S2"), "S2_state");
        sample_exporter.addSample(new AverageCellularState("S3"), "S3_state");
        sample_exporter.addSample(new AverageCellularState("S4"), "S4_state");
        sample_exporter.addSample(new AverageCellularState("S5"), "S5_state");
        defineExporter(sample_exporter, "sampler");

        defineInitialCondition(new InitialChemicalQuantity("S1", 50, new double[]{0.0, 0.0, 0.0}), "initial_chemical");
        defineSchedule(new PipetteEvent("S5", Maths.generateEmpty3DVector(), 10, 2000), "pipette1");
        defineSchedule(new PipetteEvent("S1", Maths.generateEmpty3DVector(), 50, 1250), "pipette2");
        defineSchedule(new PipetteEvent("S5", Maths.generateEmpty3DVector(), 100, 4000), "pipette3");
        defineSchedule(new PipetteEvent("S1", Maths.generateEmpty3DVector(), 150, 1250), "pipette4");
        defineSchedule(new PipetteEvent("S5", Maths.generateEmpty3DVector(), 200, 4000), "pipette5");
        defineSchedule(new PipetteEvent("S1", Maths.generateEmpty3DVector(), 250, 1250), "pipette6");
        defineSchedule(new PipetteEvent("S5", Maths.generateEmpty3DVector(), 300, 4000), "pipette7");
        defineSchedule(new PipetteEvent("S1", Maths.generateEmpty3DVector(), 350, 2500), "pipette8");
        defineSchedule(new ExportPeriodically(1.0), "periodically_write_to_file");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
