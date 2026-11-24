package simbiotics.verification.gillespie;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.plugs.base.States;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.TotalCellularState;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.initial_conditions.InitialChemicalQuantityEverywhere;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 29/11/17.
 */
public class VER_GillespieChemicalsExtra extends Model {
    public static void main(String[] args) throws IllegalAccessException{
        ParameterTemplateGenerator.writeParameterTemplate(VER_GillespieChemicalsExtra.class);
        initialise(VER_GillespieChemicalsExtra.class);
    }


    public static double world_size = 10;
    public static double radius = 0.5;
    public static double reaction_rate = 0.1;
    public static double reaction_rate2 = 0.05;
    public static int initial_population = 1;
    public static double initial_quantity = 100.0;
    public static double sample_time = 0.01;
    public static double end_time = 100;

    int n = 0;
    public void prestep(){

        if (World.getInstance().getWorldTime() > end_time){
            Simbiotics.saveAndExit();
        }
    }

    public void build() {
        SimbioticsConfig.results_dir = "verification/results/VER_GillespieChemicalsExtra/";

        // create a world domain with basic processes
        defineWorldSize(world_size);
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        defineChemicalSpecies(new Chemical("S1", 1.0, 0.0));
        defineChemicalSpecies(new Chemical("S2", 1.0, 0.0));
        defineChemicalSpecies(new Chemical("S3", 1.0, 0.0));

        // REACTION 1
        ComplexReaction reaction_1 = new ComplexReaction("reaction_1", reaction_rate);
        reaction_1.addReactant("S1", 1);
        reaction_1.addProduct("S2", 1);

        // REACTION 2
        ComplexReaction reaction_2 = new ComplexReaction("reaction_2", reaction_rate2);
        reaction_2.addReactant("S2", 1);
        reaction_2.addProduct("S3", 1);

        /*ComplexReaction reaction_2_catalysed = new ComplexReaction("reaction_2_catalysed", reaction_rate_catalysed);
        reaction_2_catalysed.addReactant("S1", 1);
        reaction_2_catalysed.addReactant("S3", 1);
        reaction_2_catalysed.addProduct("S2", 1);
        reaction_2_catalysed.addProduct("S3", 1);*/

        // ADD REACTIONS TO NETWORK, AND DEFINE AS A PROCESS/BEHAVIOUR
        GillespieReactions reactions = new GillespieReactions();
        reactions.use_extracellular_chemicals = true;

        //reactions.addSpecies(World.getInstance().getChemicalSpecies());
        reactions.addReaction(reaction_1);
        reactions.addReaction(reaction_2);
        //reactions.addReaction(reaction_2_catalysed);
        defineCellBehaviour(reactions, "reactions");

        Membrane membrane = new Membrane();
        membrane.membrane_fluxes.add(new MembraneFlux("S1", 5, false, true));
        defineCellBehaviour(membrane, "membrane");

        // DEFINE THE STATE VARIABLES THAT THE AGENT HAS
        States states = new States();
        //states.loadAllAsChemicals(World.getInstance().getChemicalSpecies());

        defineWorldSize(world_size);
        definePhysics(new StandardPhysics());
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));

        defineMorphology(new CoccusMorphology(radius), "sphere");
        defineCellSpecies(new CellSpecies("cell", Color.GREEN, states, "sphere", "membrane", "reactions"));

        defineInitialCondition(new InitialPopulation("cell", initial_population), "initial_population");
        defineInitialCondition(new InitialChemicalQuantityEverywhere("S1", 100), "initial_S1");

        //defineDevice(new ChemicalSource(Maths.generateEmpty3DVector(), new Flux("S1", 1)), "S1_source");
        Sampler sampler = new Sampler(1);
        sampler.addSample(new TotalIntracellularChemicalQuantity("S1"), "S1");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S2"), "S2");
        sampler.addSample(new TotalIntracellularChemicalQuantity("S3"), "S3");
        sampler.addSample(new TotalCellularState("S1"), "S1_state");
        sampler.addSample(new TotalCellularState("S2"), "S2_state");
        sampler.addSample(new TotalCellularState("S3"), "S3_state");
        sampler.addSample(new WorldTime(), "world_time");
        defineExporter(sampler, "sample_data");

        defineSchedule(new ExportPeriodically(sample_time), "export_periodically");

    }
}
