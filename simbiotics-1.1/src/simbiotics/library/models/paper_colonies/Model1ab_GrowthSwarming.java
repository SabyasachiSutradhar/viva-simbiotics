/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.paper_colonies;

import simbiotics.library.chemistry.Chemical;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.exporters.sampler.Sampler;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.Species;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.drawers.ConcentrationDrawerNumbers;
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
public class Model1ab_GrowthSwarming extends Model {
    public static void main(String[] args){
        initialise(Model1ab_GrowthSwarming.class);
    }

    public void build() {

        // CONSTANTS
        defineConstant("COLLISION_SPRING_CONSTANT", 150);
        defineConstant("COLLISION_SPRING_CONSTANT", 150);
        defineConstant("DIVISION_OFFSET", 0.1);
        defineConstant("SPRING_OFFSET", 0.1);
        defineConstant("SPRING_EXTENSION", 0.1);
        defineConstant("EPS_DEFAULT_DIAMETER", 0.5);

        // WORLD
        defineWorldSize(200, 25, 200);

        // PHYSICS
        PaperDisplacement displacement = new PaperDisplacement();
        displacement.boltzmann = 138e-5;
        displacement.temperature = 40;
        displacement.viscosity = 0.000001;
        displacement.range_factor = 4.5;
        displacement.rate = 50;
        definePhysics(new StandardPhysics2D(new Pair(Axis.Y, 0.0), new Collisions(), new Interactions(), new Gravity(0.75), new Friction(25), displacement));
        defineDiffusion(new StandardDiffusion(6));
        defineCollisions(new StandardCollisions());

        // CHEMICALS
        defineChemicalSpecies(new Chemical("food", 0.4, 0));

        // CELL BEHAVIOIR MODULES
        // nutrient dependent growth
        ReactionKineticGrowth oxygen_metabolism = new ReactionKineticGrowth();
        KineticReaction oxygen_reaction = new KineticReaction("oxygen_reaction");
        oxygen_reaction.setAutocatalytic(false);
        oxygen_reaction.setMaxRate(0.8);
        oxygen_reaction.setYield(1.0);
        oxygen_reaction.setCatalyst("biomass");
        oxygen_reaction.addKineticFactor(new MonodKinetic("food", 0.005));
        oxygen_metabolism.addReaction(oxygen_reaction);
        oxygen_metabolism.addYield("food", -1.0);
        oxygen_metabolism.addYield("biomass", 1.0);
        defineCellBehaviour(oxygen_metabolism, "nutrient_dependence");

        // chemotaxis
        ChemotaxisProbablistic chemotaxis = new ChemotaxisProbablistic();
        chemotaxis.addSubstanceAttractant("food");
        chemotaxis.interpolated = true;
        chemotaxis.memory_duration = 3;
        chemotaxis.run_force = 22;
        chemotaxis.rate = 80;
        chemotaxis.half_sat = 0.0000005;
        chemotaxis.p_tumble_if_ascending = 8;
        chemotaxis.p_tumble_if_descending = 60;
        defineCellBehaviour(chemotaxis, "chemotaxis_probablistic", "chemotaxis");

        // membrane
        Membrane membrane = new Membrane();
        membrane.addSubstanceTransport("food", "active", 0.001);
        defineCellBehaviour(membrane, "membrane");

        // mitosis
        defineCellBehaviour(new Mitosis(), "mitosis");

        // states
        States states = new States();
        states.add(new Species("food", "chemical"));

        // eps
        PaperSecretingCapsule eps = new PaperSecretingCapsule();
        eps.growth_rate = 0.002;
        eps.deviation = 0.0005;
        eps.volume_threshold = 0.02;
        eps.range_factor = 4.5;
        eps.max_secretions = 15;
        defineCellBehaviour(eps, "eps_capsule");

        // BACTERIAL SPECIES
        defineCellSpecies(new CellSpecies("species_b", new Color(220, 201, 178, 255), states, new Sphere(1.0), "membrane", "mitosis", "chemotaxis"));
        defineCellSpecies(new CellSpecies("species_x", new Color(175, 220, 177, 200), states, new Sphere(1.0), "eps_capsule", "membrane", "mitosis", "chemotaxis"));
        defineCellSpecies(new CellSpecies("species_y", new Color(176, 205, 220, 200), states, new Sphere(1.0), "eps_capsule", "membrane", "mitosis", "chemotaxis"));
        defineCellSpecies(new CellSpecies("species_c", new Color(220, 175, 211, 255), states, new Sphere(1.0), "membrane", "mitosis", "chemotaxis"));

        // INITIAL CELLS
        defineCellAtPosition("species_x", new double[]{-50.0, -0.0, 0.0}, "c1");
        defineCellAtPosition("species_y", new double[]{50.0, -0.0, 0.0}, "c2");

        // CAMERA
        defineDevice(new Camera("/home/jonny/desktop/growth.avi", 250), "camera");

        // DATA COLLECTION
        Sampler sample_exporter = new Sampler("/home/jonny/desktop/", 1);
        sample_exporter.addSample(new AverageIntracellularQuantity("food"), "intra_food_average");
        sample_exporter.addSample(new TotalIntracellularChemicalQuantity("food"), "intra_food");
        sample_exporter.addSample(new TotalExtracellularChemicalQuantity("food"), "extra_food");
        sample_exporter.addSample(new CellNumber("species_a"), "species_a");
        defineExporter(sample_exporter, "sampplesbro2");

        // VISUALISATION
        defineDrawer(new ConcentrationDrawerNumbers("food"));
    }


    int n = 0;
    public void prestep(){
        if(n++ == 0){
            //World.pause(25000);
            this.saveToJSON("/home/jonny/project/biofilm/gui/1ab_GrowthSwarming.json");
            simulator.getWorld().runExporters();
            simulator.getWorld().setExtracellularConcentrationEverywhere("food", 0.0003);
        }

        if(World.getInstance().getWorldTime() > 650){
            Camera camera = null;
            if((camera = World.getInstance().getDeviceCasted("camera")) != null){
                camera.stop();
                World.getInstance().finishExporters();
                Simbiotics.exit();
            }

        }
    }

}
