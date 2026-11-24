/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.paper_colonies;

import simbiotics.core.objects.BindingSite;
import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.ConcentrationDrawerNumbers;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.eps._testing.PaperSecretingCapsule;
import simbiotics.library.behaviour.membrane.Membrane;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.behaviour.motility._testing.ChemotaxisProbablistic;
import simbiotics.library.devices.video.Camera;
import simbiotics.library.exporters.sampler.samples.AverageIntracellularQuantity;
import simbiotics.library.exporters.sampler.samples.CellNumber;
import simbiotics.library.exporters.sampler.samples.TotalExtracellularChemicalQuantity;
import simbiotics.library.exporters.sampler.samples.TotalIntracellularChemicalQuantity;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics2D;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class Model1ab_GrowthSwarmingC_nutrientsourcebig extends Model {
    public static void main(String[] args){
        initialise(Model1ab_GrowthSwarmingC_nutrientsourcebig.class);
    }

    public void build() {

        // CONSTANTS
        defineConstant("COLLISION_SPRING_CONSTANT", 100);
        defineConstant("DIVISION_OFFSET", 0.1);
        defineConstant("SPRING_OFFSET", 0.1);
        defineConstant("SPRING_EXTENSION", 0.1);
        defineConstant("EPS_DEFAULT_DIAMETER", 0.65);

        // WORLD
        defineWorldSize(150, 25, 150);

        // PHYSICS
        PaperDisplacement displacement = new PaperDisplacement();
        displacement.boltzmann = 138e-5;
        displacement.temperature = 36;
        displacement.viscosity = 0.000001;
        displacement.range_factor = 3.5;
        displacement.rate = 80;
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Interactions(), new Gravity(0.75), new Friction(26), displacement));
        defineDiffusion(new StandardDiffusion(7));
        defineCollisions(new StandardCollisions());

        // CHEMICALS
        defineChemicalSpecies(new Chemical("food", 0.65, 0.0, new Color(48, 147, 220, 112)));

        // define some binding sites, in this instance two tpyes of adhesin surface structures
        defineBindingSite(new BindingSite("adhesin_a"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction1", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(10, 30)));

        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregation", "aggregate_a");

        // CELL BEHAVIOIR MODULES
        // nutrient dependent growth
        ReactionKineticGrowth oxygen_metabolism = new ReactionKineticGrowth();
        KineticReaction oxygen_reaction = new KineticReaction("oxygen_reaction");
        oxygen_reaction.setAutocatalytic(false);
        oxygen_reaction.setMaxRate(0.27);
        oxygen_reaction.setYield(1.0);
        oxygen_reaction.setCatalyst("biomass");
        oxygen_reaction.addKineticFactor(new MonodKinetic("food", 2.5e-4));
        oxygen_metabolism.addReaction(oxygen_reaction);
        oxygen_metabolism.addYield("food", -1.0);
        oxygen_metabolism.addYield("biomass", 1.0);
        defineCellBehaviour(oxygen_metabolism, "nutrient_dependence");


        // nutrient dependent growth faster
        ReactionKineticGrowth oxygen_metabolism_fast = new ReactionKineticGrowth();
        KineticReaction oxygen_reaction_fast = new KineticReaction("oxygen_reaction_fast");
        oxygen_reaction_fast.setAutocatalytic(false);
        oxygen_reaction_fast.setMaxRate(0.72);
        oxygen_reaction_fast.setYield(1.0);
        oxygen_reaction_fast.setCatalyst("biomass");
        oxygen_reaction_fast.addKineticFactor(new MonodKinetic("food", 0.0045));
        oxygen_metabolism_fast.addReaction(oxygen_reaction_fast);
        oxygen_metabolism_fast.addYield("food", -1.0);
        oxygen_metabolism_fast.addYield("biomass", 1.0);
        defineCellBehaviour(oxygen_metabolism_fast, "nutrient_dependence_fast");

        // chemotaxis
        ChemotaxisProbablistic chemotaxis = new ChemotaxisProbablistic();
        chemotaxis.addSubstanceAttractant("food");
        chemotaxis.interpolated = true;
        chemotaxis.memory_duration = 3;
        chemotaxis.run_force = 18;
        chemotaxis.rate = 75;
        chemotaxis.half_sat = 5e-7;
        chemotaxis.p_tumble_if_ascending = 17;
        chemotaxis.p_tumble_if_descending = 66;
        defineCellBehaviour(chemotaxis, "chemotaxis");

        // chemotaxis
        ChemotaxisProbablistic chemotaxis_2 = new ChemotaxisProbablistic();
        chemotaxis_2.addSubstanceAttractant("food");
        chemotaxis_2.interpolated = true;
        chemotaxis_2.memory_duration = 3;
        chemotaxis_2.run_force = 28;
        chemotaxis_2.rate = 85;
        chemotaxis_2.half_sat = 0.0000002;
        chemotaxis_2.p_tumble_if_ascending = 4;
        chemotaxis_2.p_tumble_if_descending = 70;
        defineCellBehaviour(chemotaxis_2, "chemotaxis_2");

        // membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("food", "active", 0.00075);
        defineCellBehaviour(membrane, "membrane");

        // mitosis
        defineCellBehaviour(new Mitosis(), "mitosis");

        // states
        States states = new States();
        states.add(new Species("food", "chemical"));

        // eps
        PaperSecretingCapsule eps = new PaperSecretingCapsule();
        eps.growth_rate = 0.0018;
        eps.deviation = 0.0006;
        eps.volume_threshold = 0.04;
        eps.range_factor = 5;
        eps.max_secretions = 15;
        defineCellBehaviour(eps, "eps");

        // BACTERIAL SPECIES
       // defineCellSpecies(new CellSpecies("species_a", new Color(220, 200, 152, 200), states, new Sphere(1.0), "nutrient_dependence", "eps", "membrane", "mitosis", "chemotaxis"));
        defineCellSpecies(new CellSpecies("species_a", new Color(0, 0, 0, 255), states, new Sphere(1.0), "nutrient_dependence", "membrane", "mitosis", "chemotaxis"));
        defineCellSpecies(new CellSpecies("species_b", new Color(140, 220, 195, 200), states, new Sphere(1.0), "nutrient_dependence", "eps", "membrane", "mitosis", "chemotaxis_2"));
        defineCellSpecies(new CellSpecies("species_c", new Color(150, 145, 220, 200), states, new Sphere(1.0), "nutrient_dependence_fast", "eps", "membrane", "mitosis", "chemotaxis"));

        // INITIAL CELLS
       // defineCellAtPosition("species_a", new double[]{-50.0, -0.0, -25.0}, "c1");
        //defineCellAtPosition("species_b", new double[]{50.0, -0.0, -25.0}, "c2");
       // defineCellAtPosition("species_c", new double[]{0.0, -0.0, 25.0}, "c2");
        defineCellAtPosition("species_a", new double[]{20.0, -0.0, 0.0}, "c1");
        defineCellAtPosition("species_a", new double[]{-50.0, -0.0, 15.0}, "c1");

       // defineChemicalInterface(new ChemicalPool(new double[]{-20.0, 0.0, 0.0}, new Flux("food", 1)), "food_source");
        // CAMERA
        defineDevice(new Camera("/home/jonny/desktop/growth.avi", 300), "camera");

        // DATA COLLECTION
        Sampler sample_exporter = new Sampler("/home/jonny/desktop/", 1);
        sample_exporter.addSample(new AverageIntracellularQuantity("food"), "intra_food_average");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("food"), "intra_food");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("food"), "extra_food");
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        sample_exporter.addSample(new CellNumber("species_b"), "species_b");
        sample_exporter.addSample(new CellNumber("species_c"), "species_c");
        defineExporter(sample_exporter, "growth_samples");

        // VISUALISATION
        defineDrawer(new ConcentrationDrawerNumbers("food"));
    }


    int n = 0;
    public void prestep(){
        if(n++ == 0){
            World.pause(25000);
            simulator.getWorld().runExporters();
            simulator.getWorld().setExtracellularConcentrationEverywhere("food", 0.00032);
            simulator.getWorld().setExtracellularConcentration("food", 0.21, new double[]{-20.0, 0.0, 0.0});
        }

        if(World.getInstance().getWorldTime() > 500){
            Camera camera = null;
            if((camera = World.getInstance().getDeviceCasted("camera")) != null){
                camera.stop();
                World.getInstance().finishExporters();
                Simbiotics.exit();
            }
        }
    }
}
