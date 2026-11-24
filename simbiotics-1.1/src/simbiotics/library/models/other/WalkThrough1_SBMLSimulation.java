package simbiotics.library.models.other;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.sbml.SBMLModule;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.AverageIntracellularQuantity;
import simbiotics.library.exporters.sampler.samples.TotalChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.Encoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 25/08/16.
 */
public class WalkThrough1_SBMLSimulation extends Model {

    public static void main(String[] args){
        process(args);
        initialise(WalkThrough1_SBMLSimulation.class);

    }

    // parameter file
    static String file = "data/sbml_simulation";

    // world domain size
    static double world_x;
    static double world_y;
    static double world_z;

    // physical forces
    static int physical_forces;
    static HashMap<String, Double> forces;

    // grid resolution
    static double grid_resolution;

    // chemical species
    static int chemical_species;
    static HashMap<String, Pair<Double, Double>> chemicals;

    // diffusable chemicals
    static int diffusable_chemical_species;
    static HashMap<String, String> diffusable_chemicals;

    // bacterial species
    static int bacterial_species;
    static HashMap<String, iEncoding> bacteria;

    // populations
    static HashMap<String, Integer> populations;


    public void build(){

        // WORLD DOMAIN
        defineWorldSize(world_x, world_y, world_z);

        // PHYSICAL LAWS AND DIFFUSION GRID
        StandardPhysics physics = new StandardPhysics();
        for(Map.Entry<String, Double> physical_force : forces.entrySet()){
            PhysicalForce force = null;
            if(physical_force.getKey().equals("brownian"))
                force = new Brownian(physical_force.getValue());
            if(physical_force.getKey().equals("friction"))
                force = new Friction(physical_force.getValue());
            if(physical_force.getKey().equals("gravity"))
                force = new Gravity(physical_force.getValue());


            if(force != null)
                physics.defineForce(force);
        }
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
        for(Map.Entry<String, String> diffusable_chemical : diffusable_chemicals.entrySet()){
            String chemical_id = diffusable_chemical.getKey();
            String transport_type = diffusable_chemical.getValue();
            membrane.addSubstanceTransport(chemical_id, transport_type);
        }

        defineCellBehaviour(membrane, "membrane");
        defineCellBehaviour(new RunTumble(0.25, 0.35), "run_tumble");

        // BACTERIAL SPECIES
        for(Map.Entry<String, iEncoding> bacterial_species : bacteria.entrySet()){
            iEncoding encoding = bacterial_species.getValue();

            String bacteria_id = bacterial_species.getKey();
            String colour = encoding.getData("colour");
            String morphology = encoding.getData("morphology");
            double radius = Double.valueOf((String) encoding.getData("radius"));
            String sbml_file = encoding.getData("sbml_file");

            defineCellBehaviour(new SBMLModule(sbml_file, 1, 0.1), "sbml_"+bacteria_id);
            defineCellSpecies(new CellSpecies(bacteria_id, ColourSchemeManager.getRandomColour(100), new Sphere(radius*2), "run_tumble", "membrane", "sbml_"+bacteria_id));
            definePopulation(bacteria_id, populations.get(bacteria_id));
        }

     //   defineChemicalInterface(new ChemicalSource(new double[]{0.0, 0.0, 0.0}, new Flux("S1", 500)), "s1_source");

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
        forces = new HashMap<>();
        chemicals = new HashMap<>();
        diffusable_chemicals = new HashMap<>();
        bacteria = new HashMap<>();
        populations = new HashMap<>();

        try(BufferedReader reader = new BufferedReader(new FileReader(file))){

            // WORLD SIZE
            reader.readLine();
            String line = reader.readLine();
            String[] tokens = line.split(", ");
            world_x = Double.parseDouble(tokens[0]);
            world_y = Double.parseDouble(tokens[1]);
            world_z = Double.parseDouble(tokens[2]);

            // PHYSICAL FORCES
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            physical_forces = Integer.valueOf(tokens[0]);

            for(int i = 0; i < physical_forces; i++){
                line = reader.readLine();
                tokens = line.split(", ");
                forces.put(tokens[0], Double.valueOf(tokens[1]));
            }

            // GRID RESOLUTION
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            grid_resolution = Double.valueOf(tokens[0]);

            // CHEMICAL SPECIES
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            chemical_species = Integer.valueOf(tokens[0]);

            for(int i = 0; i < chemical_species; i++){
                line = reader.readLine();
                tokens = line.split(", ");
                chemicals.put(tokens[0], new Pair(Double.valueOf(tokens[1]), Double.valueOf(tokens[2])));
            }

            // DIFFUSABLE SPECIES
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            diffusable_chemical_species = Integer.valueOf(tokens[0]);

            for(int i = 0; i < diffusable_chemical_species; i++){
                line = reader.readLine();
                tokens = line.split(", ");
                diffusable_chemicals.put(tokens[0], tokens[1]);
            }

            // BACTERIAL SPECIES
            reader.readLine();
            reader.readLine();
            line = reader.readLine();
            tokens = line.split(", ");
            bacterial_species = Integer.valueOf(tokens[0]);

            for(int i = 0; i < bacterial_species; i++){
                line = reader.readLine();
                tokens = line.split(", ");

                String species_id = tokens[0];
                iEncoding encoding = new Encoding();
                encoding.addData("colour", tokens[1]);
                encoding.addData("morphology", tokens[2]);
                encoding.addData("radius", tokens[3]);
                encoding.addData("sbml_file", tokens[4]);

                bacteria.put(species_id, encoding);
            }

            // POPULATIONS
            reader.readLine();
            reader.readLine();
            for(int i = 0; i < bacterial_species; i++){
                line = reader.readLine();
                tokens = line.split(", ");
                populations.put(tokens[0], Integer.valueOf(tokens[1]));
            }

        }catch(FileNotFoundException e){
            e.printStackTrace();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
