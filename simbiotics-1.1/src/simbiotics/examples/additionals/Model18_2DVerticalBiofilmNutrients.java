/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.examples.additionals;

import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.ConcentrationDrawerNumbers;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.ChemicalSamplingMode;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.chemicals.ChemicalField2DImageExporter;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.ExecutionTime;
import simbiotics.library.exporters.sampler.samples.WorldTime;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;
import simbiotics.core.engine.Constants;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.Pair;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class Model18_2DVerticalBiofilmNutrients extends Model {
    public static void main(String[] args){
        initialise(Model18_2DVerticalBiofilmNutrients.class);
    }

    double world_x;
    double world_y;
    double world_z;
    double diameter;

    public void build(){

        world_x = 300;
        world_y = 250;
        world_z = 10;
        diameter = 1.0;

        SimbioticsConfig.results_dir = "/home/jonny/cluster/randomtests/vertical_biofilms/attempt5/";

        Constants.defineConstant("TIME_STEP", 0.05);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(world_x, world_y, world_z);

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics2D(new Pair(Axis.Z, 0.0), new Collisions(), new Friction(5)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(6));
        defineChemicalSpecies(new Chemical("nutrient", 30.0, 0.00, new Color(153, 181, 145, 255)));

        //defineCellBehaviour(new ConstantGrowth(0.00035), "growth");
        defineCellBehaviour(new ConstantGrowth(0.1), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // set up nitrogen metabolism
        ReactionKineticGrowth nutrient_growth = new ReactionKineticGrowth();
        KineticReaction nutrient_reaction = new KineticReaction("nutrient_reaction");
        nutrient_reaction.setAutocatalytic(false);
        nutrient_reaction.setMaxRate(0.02);
        nutrient_reaction.setYield(1.0);
        nutrient_reaction.setCatalyst("biomass");
        nutrient_reaction.mode = ChemicalSamplingMode.EXTRACELLULAR;
        nutrient_reaction.addKineticFactor(new MonodKinetic("nutrient", 0.04));
        nutrient_growth.addReaction(nutrient_reaction);
        nutrient_growth.addYield("nutrient", -1.0);
        nutrient_growth.addYield("mass", 1.0);
        defineCellBehaviour(nutrient_growth, "nutrient_growth");

        ReactionKineticGrowth nutrient_growth2 = new ReactionKineticGrowth();
        KineticReaction nutrient_reaction2 = new KineticReaction("nutrient_reaction2");
        nutrient_reaction2.setAutocatalytic(false);
        nutrient_reaction2.setMaxRate(0.018);
        nutrient_reaction2.setYield(1.0);
        nutrient_reaction2.setCatalyst("biomass");
        nutrient_reaction2.addKineticFactor(new MonodKinetic("nutrient", 0.03));
        nutrient_reaction2.mode = ChemicalSamplingMode.EXTRACELLULAR;
        nutrient_growth2.addReaction(nutrient_reaction2);
        nutrient_growth2.addYield("nutrient", -1.0);
        nutrient_growth2.addYield("mass", 1.0);
        defineCellBehaviour(nutrient_growth2, "nutrient_growth2");

        defineDrawer(new ConcentrationDrawerNumbers("nutrient"));
        // define the cell species
        defineMorphology(new CoccusMorphology(0.5), "small_coccus");
        defineMorphology(new CoccusMorphology(0.8), "large_coccus");
        defineCellSpecies(new CellSpecies("species_a", new Color(220, 138, 65, 175), "small_coccus", "nutrient_growth", "mitosis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(85, 132, 220, 175), "large_coccus", "nutrient_growth2", "mitosis"));

        // define the cell populations
        generateCells("species_a", 15);
        generateCells("species_b", 10);

        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("nutrient", 0.005));

        // set up the fluxes used for the bactostat
        ArrayList<ChemicalFlux> bacteria_flux = new ArrayList<>();
        bacteria_flux.add(new ChemicalFlux("species_a", 0.2));

        // set up the chemostat and bactostat devices with their respective fluxes
        defineDevice(new Chemostat(chemical_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "chemostat");
        //defineDevice(new Bactostat(bacteria_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "bactostat");


       // defineDevice(new ChemicalFeld2DImager(Axis.X, 5.0, Axis.Y, 5.0, 0.0), "chemical_sampler");
        ChemicalField2DImageExporter chemical_field = new ChemicalField2DImageExporter(300.0, "chemical_sampler");
        chemical_field.chemical_id = "nutrient";
       // defineExporter(chemical_field, "chemical_field");

        // DATA COLLECTION
        defineExporter(new GeometryImageExporter(300.0), "geometry_image");
        Sampler sample_exporter = new Sampler(10);
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new WorldTime(), "world_time");
        sample_exporter.addSample(new ExecutionTime(), "simulation_time");
        defineExporter(sample_exporter, "population_size");


        Camera camera = new Camera(SimbioticsConfig.results_dir + "2D_colony.avi", 300);
        camera.setFrameRate(15);
        defineDevice(camera, "camera");
    }
    int n = 0;
    public void prestep(){
        if(n++ == 0){
            World.getInstance().setExtracellularConcentrationEverywhere("nutrient", 0.1);
            World.getInstance().pause(0);
        }

        if(World.getInstance().getWorldTime() > 4000)
            ((Chemostat)getDevice("chemostat")).active = false;
    }

    public void generateCells(String species_id, double number){
        for(int i = 0; i < number; i++){
            double y = -(world_y/2) + (diameter /2);
            double x = ((-world_x/2) + diameter) + ((Math.random() * (world_x)) - 2* diameter);
            x = x < (-world_x/2) ? (-world_x/2) + 1: x > (world_x/2) ? (world_x/2) - 1 : x;

            defineCellAtPosition(species_id, new double[]{x, y, 0.0});
        }
    }
}
