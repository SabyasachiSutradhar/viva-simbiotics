package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.chemistry.ChemicalSource;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.plugs.base.States;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.GillespieReactions;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.*;
import simbiotics.library.initial_conditions.InitialCellPosition;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.models.autocatalytic_sets.RAFs.CompartmentCounterExporter;
import simbiotics.library.models.autocatalytic_sets.RAFs.RAFReporter;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.ComplexReaction;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.MembraneFlux;
import simbiotics.library.structures.Pair;
import simbiotics.library.structures.Position;

import java.awt.*;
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
public class RAFModelGUI extends Model {

    public static void main(String[] args){
        //processParameters(file);
        initialise(RAFModelGUI.class);

    }

    int n = 0;
    public void poststep(){
        if(n++ == 0)
            this.saveToJSON("/home/jonny/project/biofilm/examples/models/raf.json");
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
    static HashMap<Position, ArrayList<ChemicalFlux>> chemical_sources;

    // diffusable chemicals
    static ArrayList<String> diffusable_chemicals;

    // reaction network
    static HashMap<Pair<ArrayList<String>, ArrayList<String>>, Double> reaction_network;

    // populations
    static int population;

    // colour threshold
    static double threshold;

    // pause time
    static int pause_time;

    // camera stuff
    static String camera_file_path;
    static int camera_frame_interval_in_iterations;
    static int camera_frames_per_second;

    // sample rate
    static int sample_rate;

    public void build(){

        defineConstant("INITIAL_VOLUME_VARIATION", 0.0);
        defineConstant("TIME_STEP", 0.01);

        // PROCESS THE PARAMETER FILE
        processParameters(file);
        //processParameters("data/raf_set_model");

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
        for(String diffusable_chemical : diffusable_chemicals){
            double diffusion_rate = World.getInstance().getChemicalMap().get(diffusable_chemical).getDiffusionConstant();
            membrane.membrane_fluxes.add(new MembraneFlux(diffusable_chemical, diffusion_rate, true, true));
        }

        // CHEMICAL SOURCES
        int x = 0;
        for(Map.Entry<Position, ArrayList<ChemicalFlux>> source: chemical_sources.entrySet()){
            double[] position = source.getKey().array();
            for(ChemicalFlux flux : source.getValue()){
                String chemical_id = flux.getSpeciesId();
                double rate = flux.getRate();
                defineDevice(new ChemicalSource(position, new ChemicalFlux(chemical_id, rate)), "source_" + (x++) + "_" + chemical_id);
            }
        }

        // REACTION NETWORK
        GillespieReactions reactions = new GillespieReactions();
        //reactions.addSpecies(World.getInstance().getChemicalSpecies());
        x = 0;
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
        defineCellBehaviour(reporter, "raf_reporter");
        defineCellBehaviour(reactions, "gillespie");
        defineCellBehaviour(membrane, "membrane");
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("my_cell_type", Color.BLACK, states, "sphere", "membrane", "gillespie", "raf_reporter"));
        defineInitialCondition(new InitialCellPosition("my_cell_type", "c1", 0.0, 0.0, 0.0), "single_cell");
        defineInitialCondition(new InitialPopulation("my_cell_type", population - 1), "initial_population");


        // DATA COLLECTION
        Sampler sampler = new Sampler(sample_rate);
        for(Map.Entry<String, Pair<Double, Double>> chemical_species : chemicals.entrySet()){
            String chemical_id = chemical_species.getKey();
            sampler.addSample(new TotalChemicalQuantity(chemical_id), chemical_id + "_total");
            sampler.addSample(new TotalExtracellularChemicalQuantity(chemical_id), chemical_id+"_extracellular");
            sampler.addSample(new TotalIntracellularChemicalQuantity(chemical_id), chemical_id+"_intracellular");
            sampler.addSample(new TotalCellularState(chemical_id), chemical_id+"_state");
            sampler.addSample(new AverageIntracellularQuantity(chemical_id), chemical_id+"_intracellular_average");
        }


        defineExporter(sampler, "sample_data");
        defineExporter(new CompartmentCounterExporter(sample_rate), "compartment_counter");

        Sampler single_cell_data = new Sampler(sample_rate);
        for(Map.Entry<String, Pair<Double, Double>> chemical_species : chemicals.entrySet()){
            String chemical_id = chemical_species.getKey();
            single_cell_data.addSample(new CellularState(chemical_id, "c1"), chemical_id + "_total");
        }
        defineExporter(single_cell_data, "single_cell_data");

        defineSchedule(new ExportPeriodically(sample_rate), "export_periodically");

        // CAMERA
        Camera camera = new Camera(SimbioticsConfig.results_dir + camera_file_path, camera_frame_interval_in_iterations);
        camera.run_automatically = false;
        camera.setFrameRate(camera_frames_per_second);
        defineDevice(camera, "camera");

    }

    public static void processParameters(String file){
        chemicals = new HashMap<>();
        chemical_sources = new HashMap<>();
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

            // CHEMICAL SOURCES
            reader.readLine();
            reader.readLine();
            while(true){
                line = reader.readLine();
                if(line.isEmpty())
                    break;
                tokens = line.split(" = ");
                String[] position_tokens = tokens[0].split(", ");
                String[] flux_tokens = tokens[1].split(", ");
                double x = Double.parseDouble(position_tokens[0]);
                double y = _3D ? Double.parseDouble(position_tokens[1]) : 0;
                double z = Double.parseDouble(position_tokens[2]);
                String chemical_id = flux_tokens[0];
                double rate = Double.parseDouble(flux_tokens[1]);
                Position position = new Position(x, y, z);
                ChemicalFlux flux = new ChemicalFlux(chemical_id, rate);
                ArrayList<ChemicalFlux> fluxes = null;

                if(chemical_sources.containsKey(position))
                    fluxes = chemical_sources.get(position);
                else
                    fluxes = new ArrayList<>();

                fluxes.add(flux);
                chemical_sources.put(position, fluxes);
            }

            // REACTION NETWORK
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

            // PAUSE TIME
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            pause_time = Integer.valueOf(tokens[0]);

            // CAMERA PARAMETERS
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(" = ");
            camera_frames_per_second = Integer.valueOf(tokens[1]);
            line = reader.readLine();
            tokens = line.split(" = ");
            camera_frame_interval_in_iterations = Integer.valueOf(tokens[1]);
            line = reader.readLine();
            tokens = line.split(" = ");
            camera_file_path = tokens[1];

            // DATA SAMPLE RATE
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            sample_rate = Integer.valueOf(tokens[0]);

        }catch(FileNotFoundException e){
            e.printStackTrace();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
