package simbiotics.verification.gillespie;

import simbiotics.core.engine.Simbiotics;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialIntracellularChemicalQuantity;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.plugs.base.States;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.orientation.Axis;

import java.awt.*;

/**
 * Created by jonny on 29/11/17.
 */
public class VER_Gillespie2 extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_Gillespie2.class);
        initialise(VER_Gillespie2.class);
    }


    public static double world_size = 10;
    public static double radius = 0.5;
    public static double reaction_rate = 0.1;
    public static double reaction_rate2 = 0.05;
    public static int initial_population = 1;
    public static double initial_quantity = 100.0;
    public static double sample_time = 1.0;
    public static double end_time = 100;

    int n = 0;
    public void prestep(){
        if (World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();

    }

    public void build() {

        SimbioticsConfig.results_dir = "verification/results/VER_Gillespie2/";

        // create a world domain with basic processes
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        defineChemicalSpecies(new Chemical("S1"));
        defineChemicalSpecies(new Chemical("S2"));
        defineChemicalSpecies(new Chemical("S3"));
        defineChemicalSpecies(new Chemical("S4"));

        // REACTION 1
        ComplexReaction reaction_1 = new ComplexReaction("reaction_1", reaction_rate);
        reaction_1.addReactant("S1", 1);
        reaction_1.addProduct("S2", 1);

        // REACTION 2
        ComplexReaction reaction_2 = new ComplexReaction("reaction_2", reaction_rate2);
        reaction_2.addReactant("S2", 1);
        reaction_2.addProduct("S3", 1);

        // REACTION 3
        ComplexReaction reaction_3 = new ComplexReaction("reaction_3", reaction_rate2);
        reaction_3.addReactant("S2", 1);
        reaction_3.addReactant("S3", 1);
        reaction_3.addProduct("S4", 2);

        /*ComplexReaction reaction_2_catalysed = new ComplexReaction("reaction_2_catalysed", reaction_rate_catalysed);
        reaction_2_catalysed.addReactant("S1", 1);
        reaction_2_catalysed.addReactant("S3", 1);
        reaction_2_catalysed.addProduct("S2", 1);
        reaction_2_catalysed.addProduct("S3", 1);*/

        // ADD REACTIONS TO NETWORK, AND DEFINE AS A PROCESS/BEHAVIOUR
        GillespieReactions reactions = new GillespieReactions();
        reactions.use_extracellular_chemicals = false;
        reactions.addAllSpecies(World.getInstance().getChemicalSpecies());
        reactions.addReaction(reaction_1);
        reactions.addReaction(reaction_2);
        reactions.addReaction(reaction_3);
        //reactions.addReaction(reaction_2_catalysed);
        defineCellBehaviour(reactions, "reactions");

        // DEFINE THE STATE VARIABLES THAT THE AGENT HAS
        States states = new States();
        states.loadAllAsChemicals(World.getInstance().getChemicalSpecies());

        defineWorldSize(world_size);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        defineMorphology(new CoccusMorphology(radius), "sphere");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, states, "sphere", "reactions"));

        defineInitialCondition(new InitialPopulation("cell", initial_population), "initial_population");
        defineInitialCondition(new InitialIntracellularChemicalQuantity("cell", "S1", initial_quantity), "initial_chemical");

        Sampler sampler = new Sampler(sample_time);
        sampler.addSample(new TotalChemicalQuantity("S1"), "S1_total");
        sampler.addSample(new TotalChemicalQuantity("S2"), "S2_total");
        sampler.addSample(new TotalChemicalQuantity("S3"), "S3_total");
        sampler.addSample(new TotalChemicalQuantity("S4"), "S4_total");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S1"), "S1_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S2"), "S2_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S3"), "S3_extra");
        sampler.addSample(new TotalExtracellularChemicalQuantity("S4"), "S4_extra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S3"), "S3_intra");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S4"), "S4_intra");
        sampler.addSample(new TotalCellularState("S1"), "S1_state");
        sampler.addSample(new TotalCellularState("S2"), "S2_state");
        sampler.addSample(new TotalCellularState("S3"), "S3_state");
        sampler.addSample(new TotalCellularState("S4"), "S4_state");
        sampler.addSample(new WorldTime(), "world_time");

        defineExporter(sampler, "sample_data");

        defineSchedule(new ExportPeriodically(sample_time), "export_periodically");

    }
}
