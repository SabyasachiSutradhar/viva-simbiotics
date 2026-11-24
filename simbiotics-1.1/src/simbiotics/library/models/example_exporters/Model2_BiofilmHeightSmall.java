/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.example_exporters;

import simbiotics.core.objects.BindingSite;
import simbiotics.library.chemistry.Chemical;
import simbiotics.library.structures.BacterialFlux;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.library.structures.ChemicalFlux;
import simbiotics.library.structures.Pair;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.eps.EPSProduction;
import simbiotics.library.behaviour.membrane.Secretor;
import simbiotics.library.behaviour.motility.Chemotaxis;
import simbiotics.library.devices.bactostat.Bactostat;
import simbiotics.library.devices.biofilm_height.BiofilmHeight;
import simbiotics.library.devices.chemostat.Chemostat;
import simbiotics.library.exporters.biofilm.height.BiofilmHeightExporter;
import simbiotics.library.exporters.physical_dynamics.InteractionExporter;
import simbiotics.library.exporters.imaging.PopulationImageExporter;
import simbiotics.library.exporters.performance_monitoring.TimersExporter;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.ReactionKineticGrowth;
import simbiotics.library.behaviour.metabolism.reaction.KineticReaction;
import simbiotics.library.behaviour.metabolism.reaction.kinetic_factors.MonodKinetic;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;
import simbiotics.library.links.complex.BiofilmSensor;
import simbiotics.library.links.complex.VariableChanger;
import simbiotics.plugs.base.Links;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 *
 * [Model3_Biofilm]
 * Model description:
 *
 * In this model we create two species of bacteria which may form a primitive biofilm.
 * The green species may adhere to the bottom substratum to and form a microcolony, the red species may only adhere to the green species.
 * We start with a well mixed solution of planktonic cells.
 */
public class Model2_BiofilmHeightSmall extends Model {
    public static void main(String[] args){
        initialise(Model2_BiofilmHeightSmall.class);
    }

    public void build(){

        SimbioticsConfig.results_dir = "../results/";
        SimbioticsConfig.max_nodes_per_pm = 25000;

        // define the timestep
        defineConstant("TIME_STEP", 0.05);

        // create a world domain which is 20x40x20 micrometers
        defineWorldSize(250, 150, 250);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"boundary_structure"}))));

        // define the physics solver (StandardPhysics implements verlet integration) and add force components
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(0.1), new Brownian(2.4), new Friction(2)));

        // define the diffusion solver (StandardDiffusion implements a finite-volume method of Fick's law) and an integer of how many binary divisions to preform on the world domain
        defineDiffusion(new StandardDiffusion(3));

        // define the collision solver (StandardCollisions implements a mass-spring system)
        defineCollisions(new StandardCollisions());

        // define substance_b with its diffusion and degradation rates
        defineChemicalSpecies(new Chemical("substance_b", 50, 0.5));
        defineChemicalSpecies(new Chemical("acid", 50, 0.5));

        // define the binding sites
        defineBindingSite(new BindingSite("adhesin_a"));
        defineBindingSite(new BindingSite("adhesin_b"));

        // define the interactions which occur between adhesins
        defineInteraction(new SpecificInteraction("interaction_a_a", new Pair("adhesin_a", "adhesin_a"), new SpringMechanism(40, 30)));
        defineInteraction(new SpecificInteraction("interaction_a_b", new Pair("adhesin_a", "adhesin_b"), new SpringMechanism(100, 85)));
        //defineInteraction(new SpecificInteraction("interaction_b_b", new Pair("adhesin_b", "adhesin_b"), new InteractionTemplate(60, 35)));

        // define the interaciton between species_a's adhesin, adhesin_a, and the environmental_structure
        defineInteraction(new SpecificInteraction("interaction_a_boundary", new Pair("adhesin_a", "boundary_structure"), new SpringMechanism(100, 100)));

        // define the cell behaviour module which implements cell-adhesin functionality
        defineCellBehaviour(new CellAdhesion("adhesin_a"), "aggregate_a");
        defineCellBehaviour(new CellAdhesion("adhesin_b"), "aggregate_b");

        // define the secretor which species_a has to secrete substance_b, it has a secretion rate of 100 and is initially inactive
        defineCellBehaviour(new Secretor("substance_b", 100), "secrete_substance_b");

        // define the species_a's constant growth module
        defineCellBehaviour(new ConstantGrowth(0.00025, 0.00015), "growth_a");

        // define species_b's oxygen chemotaxis module
        defineCellBehaviour(new Chemotaxis("substance_b", 50, 50, 50), "chemotaxis");

        // define the species_a's constant growth module
        defineCellBehaviour(new EPSProduction(0.0015, 0.0015, 0.07), "secreting_capsule");

        // define species_b's substance dependent growth module
        ReactionKineticGrowth dependent_growth = new ReactionKineticGrowth();
        KineticReaction growth_reaction = new KineticReaction("growth_reaction");
        growth_reaction.setAutocatalytic(false);
        growth_reaction.setMaxRate(0.00025);
        growth_reaction.setYield(1.0);
        growth_reaction.addKineticFactor(new MonodKinetic("substance_b", 0.005));
        dependent_growth.addReaction(growth_reaction);
        dependent_growth.addYield("substance_b", -1.0);
        dependent_growth.addYield("biomass", 1.0);
        defineCellBehaviour(dependent_growth, "growth_b");

        // define the cell states
        States states_a = new States("states_b");
        states_a.add("SESSILE", false);
        States states_b = new States("states_b");
        states_b.add("SESSILE", false);

        // define links
        Links links_a = new Links();
        links_a.add(new BindStateToBehaviourActivity("SESSILE", "secrete_substance_b"));
        links_a.add(new BiofilmSensor("aggregate_a", "SESSILE"));
        links_a.add(new VariableChanger(new Pair("SESSILE", "growth_a"), new Pair("growth_rate", 0.0004)));
        links_a.add(new VariableChanger(new Pair("SESSILE", "growth_a"), new Pair("deviation", 0.0004)));
        Links links_b = new Links();
        links_b.add(new BiofilmSensor("aggregate_b", "SESSILE"));
        links_b.add(new VariableChanger(new Pair("SESSILE", "chemotaxis"), new Pair("run_force", 1)));
        links_b.add(new BindStateToBehaviourActivity("SESSILE", "secreting_capsule"));

        // define the cell species
        defineCellSpecies(new CellSpecies(
                "species_a", new Color(70, 220, 15, 175), states_a, links_a, new Sphere(0.9),
                "aggregate_a", "growth_a", "secrete_substance_b")
        );
        defineCellSpecies(new CellSpecies(
                "species_b", new Color(216, 58, 58, 175), states_b, links_b, new Sphere(1.2),
                "aggregate_b", "growth_b", "chemotaxis", "secreting_capsule")
        );

        // define the cell populations
        definePopulation("species_a", 300);
        definePopulation("species_b", 400);

        // set up the fluxes used for the chemostat
        ArrayList<ChemicalFlux> chemical_flux = new ArrayList<>();
        chemical_flux.add(new ChemicalFlux("acid", 100));

        // set up the fluxes used for the bactostat
        ArrayList<BacterialFlux> bacteria_flux = new ArrayList<>();
        bacteria_flux.add(new BacterialFlux("species_a", 0.1));
        bacteria_flux.add(new BacterialFlux("species_b", 0.08));

        // define up the chemostat and bactostat devices with their respective fluxes
        defineDevice(new Chemostat(chemical_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "chemostat");
        defineDevice(new Bactostat(bacteria_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "bactostat");

        // define the biofilm height measuring device
        defineDevice(new BiofilmHeight(2, 2), "biofilm_height");

        // define the exporters
        double period = 50;
        defineExporter(new BiofilmHeightExporter("biofilm_height", period), "biofilm_height_data");
        defineExporter(new PopulationImageExporter(period), "population_image_data");
        defineExporter(new InteractionExporter(5), "bond_data");
        defineExporter(new TimersExporter(5), "timer_data");

        // export the data periodically
        defineSchedule(new ExportPeriodically(5), "periodic_exporter");
    }
}
