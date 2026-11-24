package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.States;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageIntracellularQuantity;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.models.autocatalytic_sets.RAFs.RAFReporter;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.Pair;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 25/08/16.
 */
public class RAFModelOld extends Model {

    public static void main(String[] args){
        process(args);
        initialise(RAFModelOld.class);

    }

    // parameter file
    static String file = "data/raf_set_model";

    // world type
    static boolean _3D = false;

    // world domain size
    static double world_x;
    static double world_y;
    static double world_z;

    // grid resolution
    static double grid_resolution;

    // chemical species
    static HashMap<String, Pair<Double, Double>> chemicals;

    // diffusable chemicals
    static ArrayList<String> diffusable_chemicals;

    // reaction network
    static HashMap<Pair<ArrayList<String>, ArrayList<String>>, Double> reaction_network;

    // populations
    static int population;

    // colour threshold
    static double threshold;


    public void build(){

        // WORLD DOMAIN
        defineWorldSize(world_x, world_y, world_z);

        // PHYSICAL LAWS AND DIFFUSION GRID
        PhysicsSolver physics = null;
        if(_3D)
            physics = new StandardPhysics(new Collisions(), new Friction(10));
        else
            physics = new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Friction(10));

        definePhysics(physics);
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(world_x > world_y ? world_x > world_z ? world_x : world_z : world_y, grid_resolution));

        // CHEMICAL SPECIES
        for(Map.Entry<String, Pair<Double, Double>> chemical_species : chemicals.entrySet()){
            String chemical_id = chemical_species.getKey();
            double diffusion_rate = chemical_species.getValue().getKey();
            double degradation_rate = chemical_species.getValue().getValue();

            defineChemicalSpecies(new Chemical(chemical_id, diffusion_rate, degradation_rate));
        }

        // DIFFUSABLE CHEMICALS (MEMBRANE)
        Membrane membrane = new Membrane();
        for(String diffusable_chemical : diffusable_chemicals)
            membrane.addSubstanceTransport(diffusable_chemical, "passive");

        // REACTION NETWORK
        GillespieReactions reactions = new GillespieReactions();
        reactions.addAllSpecies(World.getInstance().getChemicalSpecies());
        int x = 0;
        for(Map.Entry<Pair<ArrayList<String>, ArrayList<String>>, Double> reaction : reaction_network.entrySet()){
            ArrayList<String> reactants = reaction.getKey().getKey();
            ArrayList<String> products = reaction.getKey().getValue();
            double rate = reaction.getValue();

            ComplexReaction new_reaction = new ComplexReaction("reaction_"+x, rate);
            for(String reactant : reactants)
                new_reaction.addReactant(reactant, 1);
            for(String product : products)
                new_reaction.addProduct(product, 1);
            reactions.addReaction(new_reaction);

            x++;
        }

        States states = new States();
        states.loadAllAsChemicals(World.getInstance().getChemicalSpecies());
        RAFReporter reporter = new RAFReporter(threshold);
        reporter.addReactions(reactions.reactions.keySet());
        defineCellBehaviour(reporter, "reporter");
        defineCellBehaviour(reactions, "reactions");
        defineCellBehaviour(membrane, "membrane");
        defineCellSpecies(new CellSpecies("my_cell_type", ColourSchemeManager.getRandomColour(100), states, new Sphere(1), "membrane", "reactions", "reporter"));
        definePopulation("my_cell_type", population);

        // CHEMICAL INTERFACES
        double food_influx_rate = 300;
        double[] position = Maths.get3DPosition(new double[]{world_x/2, _3D ? world_y/2 : 0, world_z/2});
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("1", food_influx_rate)), "1_input");
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("0", food_influx_rate)), "0_input");
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("10", food_influx_rate)), "10_input");
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("11", food_influx_rate)), "11_input");
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("01", food_influx_rate)), "01_input");
        defineChemicalInterface(new ChemicalSource(position, new ChemicalFlux("00", food_influx_rate)), "00_input");

        // DATA COLLECTION
        Sampler sampler = new Sampler(1);

        for(Map.Entry<String, Pair<Double, Double>> chemical_species : chemicals.entrySet()){
            String chemical_id = chemical_species.getKey();
            sampler.addSample(new TotalChemicalQuantity(chemical_id), chemical_id + "_total");
            sampler.addSample(new TotalExtracellularChemicalQuantity(chemical_id), chemical_id+"_extracellular");
            sampler.addSample(new TotalIntracellularChemicalQuantity(chemical_id), chemical_id+"_intracellular");
            sampler.addSample(new AverageIntracellularQuantity(chemical_id), chemical_id+"_intracellular_average");
        }


        defineExporter(sampler, "sample_data");

    }

    public static void process(String[] args){
        chemicals = new HashMap<>();
        diffusable_chemicals = new ArrayList<>();
        reaction_network = new HashMap<>();

        try(BufferedReader reader = new BufferedReader(new FileReader(file))){

            // WORLD TYPE
            reader.readLine();
            String line = reader.readLine();
            String[] tokens = line.split(", ");
            String world_type = tokens[0];
            if(world_type.equals("3D"))
                _3D = true;

            // WORLD SIZE
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            world_x = Double.parseDouble(tokens[0]);
            world_y = Double.parseDouble(tokens[1]);
            world_z = Double.parseDouble(tokens[2]);

            // GRID RESOLUTION
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            grid_resolution = Double.valueOf(tokens[0]);

            // CHEMICAL SPECIES
            reader.readLine();
            reader.readLine();
            while(true){
                line = reader.readLine();
                if(line.isEmpty())
                    break;
                tokens = line.split(", ");
                chemicals.put(tokens[0], new Pair(Double.valueOf(tokens[1]), Double.valueOf(tokens[2])));
            }

            // DIFFUSABLE SPECIES
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            for(String diffusable_chemical : tokens)
                diffusable_chemicals.add(diffusable_chemical);

            // REACTION NETWORK
            reader.readLine();
            reader.readLine();
            while(true){
                line = reader.readLine();
                if(line.isEmpty())
                    break;
                tokens = line.split(", ");
                double rate = Double.valueOf(tokens[1]);

                String[] reaction = tokens[0].split(" -> ");
                String[] reactants = reaction[0].split(" \\+ ");
                String[] products = reaction[1].split(" \\+ ");

                ArrayList<String> the_reactants = new ArrayList<>();
                ArrayList<String> the_products = new ArrayList<>();
                for(String reactant : reactants)
                    the_reactants.add(reactant);
                for(String product : products)
                    the_products.add(product);

                reaction_network.put(new Pair(the_reactants, the_products), rate);
            }


            // POPULATIONS
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            population = Integer.valueOf(tokens[0]);

            // COLOUR THRESHOLD
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            threshold = Double.valueOf(tokens[0]);

        }catch(FileNotFoundException e){
            e.printStackTrace();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
