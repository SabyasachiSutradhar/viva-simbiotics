package simbiotics.examples.additionals;

import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Library;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.grn.examples.ProductionGRN;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageCellularState;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.initial_conditions.InitialChemicalQuantity;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.schedules.pipette.PipetteEvent;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.Pair;
import simbiotics.utils.maths.Maths;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model16_GillespieOld extends Model {
    public static void main(String[] args){
        initialise(Model16_GillespieOld.class);
    }

    public void build() {


        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(20, 40, 20);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(0));

        defineChemicalSpecies(new Chemical("Q", 5, 0.1));
        defineChemicalSpecies(new Chemical("ESQ", 10, 0.1));
        defineChemicalSpecies(new Chemical("D", 5, 0.5));
        defineChemicalSpecies(new Chemical("F", 5, 0.1));
        defineChemicalSpecies(new Chemical("E_primer", 0.1, 0));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define the cell behaviour module which implements cell-adhesin functionality
        GillespieReactions reactions = new GillespieReactions();
        reactions.addSpecies("E");
        reactions.addSpecies("E_primer");
        reactions.addSpecies("S");
        reactions.addSpecies("Q");
        reactions.addSpecies("D");
        reactions.addSpecies("F");
        reactions.addSpecies("ESQ");

        ComplexReaction create_e = new ComplexReaction("create_e", 0.4);
        create_e.addReactant("E_primer", 1);
        create_e.addProduct("E", 1);
        ComplexReaction create_s = new ComplexReaction("create_s", 0.08);
        create_s.addProduct("S", 1);
        ComplexReaction create_q = new ComplexReaction("create_q", 0.8);
        create_q.addProduct("Q", 1);
        ComplexReaction degrade_s = new ComplexReaction("degrade_s", 0.1);
        degrade_s.addReactant("S", 1);
        ComplexReaction degrade_e = new ComplexReaction("degrade_e", 0.00004);
        degrade_e.addReactant("E", 1);
        ComplexReaction degrade_q = new ComplexReaction("degrade_q", 0.03);
        degrade_q.addReactant("Q", 1);
        ComplexReaction degrade_f = new ComplexReaction("degrade_f", 0.2);
        degrade_f.addReactant("F", 1);
        ComplexReaction degrade_esq = new ComplexReaction("degrade_esq", 0.001);
        degrade_esq.addReactant("ESQ", 1);
        ComplexReaction complex = new ComplexReaction("complex", 0.01); //0.0005
        complex.addReactant("E", 1);
        complex.addReactant("S", 1);
        complex.addReactant("Q", 1);
        complex.addProduct("ESQ", 1);
        ComplexReaction complex_consume = new ComplexReaction("complex_consume", 0.01);
        complex_consume.addReactant("ESQ", 1);
        complex_consume.addReactant("D", 1);
        complex_consume.addProduct("F", 1);

        reactions.addReaction(create_e);
        reactions.addReaction(create_s);
        reactions.addReaction(create_q);
        //reactions.addReaction(degrade_s);
        //reactions.addReaction(degrade_e);
        //reactions.addReaction(degrade_q);
        //reactions.addReaction(degrade_f);
       // reactions.addReaction(degrade_esq);
        reactions.addReaction(complex);
        reactions.addReaction(complex_consume);

        defineCellBehaviour(reactions, "reactions");

        States states = new States();
        states.add(new Species("E", "component", 10));
        states.add(new Species("E_primer", "component", 0));
        states.add(new Species("S", "component", 10));
        states.add(new Species("F", "chemical", 0));
        states.add(new Species("D", "chemical", 0));
        states.add(new Species("Q", "chemical", 0));
        states.add(new Species("ESQ", "chemical", 0));

        // membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("ESQ", "active", -0.01);
        membrane.addSubstanceTransport("D", "active", 10.0);
        membrane.addSubstanceTransport("F", "active", -1.0);
        membrane.addSubstanceTransport("E_primer", "active", 1.0);
        defineCellBehaviour(membrane, "membrane");

        defineCellBehaviour(new ProductionGRN(), "production");

        // define the cell species
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("species_a", new Color(70, 220, 15, 175), "sphere", "reactions", "membrane", "production"));
        defineCellSpecies(new CellSpecies("species_b", new Color(216, 58, 58, 175), "sphere"));

        // define chemical input to system
       // defineChemicalInterface(new ChemicalSource(new double[]{9, 0, 0}, new Flux("D", 100)), "d_input");

        // define the cell populations
        defineInitialCondition(new InitialPopulation("species_a", 100), "initial1");
        defineInitialCondition(new InitialPopulation("species_b", 10), "initial2");

        Sampler sample_exporter = new Sampler(1);
        sample_exporter.addSample(new TotalChemicalQuantity("E_primer"), "E_primer_total");
        sample_exporter.addSample(new AverageCellularState("E"), "E");
        sample_exporter.addSample(new AverageCellularState("E_primer"), "E_primer");
        sample_exporter.addSample(new AverageCellularState("S"), "S");
        sample_exporter.addSample(new AverageCellularState("Q"), "Q");
        sample_exporter.addSample(new AverageCellularState("D"), "D");
        sample_exporter.addSample(new AverageCellularState("F"), "F");
        sample_exporter.addSample(new AverageCellularState("ESQ"), "ESQ");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("E"), "E_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("E_primer"), "E_primer_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("S"), "S_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("Q"), "Q_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("ESQ"), "ESQ_intra");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("D"), "D_intra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("D"), "D_extra");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("ESQ"), "extracellular_ESQ");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("F"), "extracellular_F");
        sample_exporter.addSample(new TotalChemicalQuantity("D"), "total_D");
        defineExporter(sample_exporter, "sampler");

        defineInitialCondition(new InitialChemicalQuantity("D", 50, new double[]{0.0, 0.0, 0.0}), "initial_chemical");
        defineSchedule(new PipetteEvent("E_primer", Maths.generateEmpty3DVector(), 10, 2000), "pipette1");
        defineSchedule(new PipetteEvent("D", Maths.generateEmpty3DVector(), 50, 1250), "pipette2");
        defineSchedule(new PipetteEvent("E_primer", Maths.generateEmpty3DVector(), 300, 4000), "pipette3");
        defineSchedule(new PipetteEvent("D", Maths.generateEmpty3DVector(), 300, 1250), "pipette4");
        defineSchedule(new PipetteEvent("E_primer", Maths.generateEmpty3DVector(), 550, 4000), "pipette5");
        defineSchedule(new PipetteEvent("D", Maths.generateEmpty3DVector(), 550, 1250), "pipette6");
        defineSchedule(new PipetteEvent("E_primer", Maths.generateEmpty3DVector(), 800, 4000), "pipette7");
        defineSchedule(new PipetteEvent("D", Maths.generateEmpty3DVector(), 800, 2500), "pipette8");
        defineSchedule(new ExportPeriodically(1.0), "periodically_write_to_file");
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON(Library.getExamplesFileName(this.getClass()));
        }
    }
}
