package simbiotics.examples;

import simbiotics.core.objects.BindingSite;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.core.boundaries.EnvironmentInterface;
import simbiotics.core.engine.Simbiotics;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.eps.EPSProduction;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.devices.bactostat.Bactostat;
import simbiotics.library.exporters.imaging.GeometryImageExporter;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.library.links.complex.BiofilmSensor;
import simbiotics.library.links.complex.SurfaceSensor;
import simbiotics.library.models.biofilms.ParameterModifierWithGrowth;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.*;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.library.structures.BacterialFlux;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.plugs.base.Links;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.States;
import simbiotics.utils.files.ParameterTemplateGenerator;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.core.engine.Constants;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 09/09/17.
 */

public class Model23_BiofilmColonisation extends Model {
    public static void main(String[] args){
        Model.initialise(Model23_BiofilmColonisation.class);
    }

    public static double collision_constant = 20;
    public static double gravity_constant = 2.0;
    public static double brownian_constant = 0.2;
    public static double friction_constant = 2.0;

    public static double wt_wt_k = 10.0;
    public static double wt_k = 10.0;
    public static double csra_csra_k= 40.0;
    public static double csra_k = 40.0;
    public static double pga_pga_k = 80.0;
    public static double pga_k = 80.0;

    public static double division_offset = 0.1;
    public static double p_end_run = 0.35;
    public static double p_end_tumble = 0.25;

    public static double world_x = 50;
    public static double world_y = 10;
    public static double world_z = 50;

    public static int initial_population = 100;

    public static String species_id = "pga";
    public static boolean bactostat = true;
    public static double bactostat_flux = 0.2;

    public static double image_period = 50.0;
    public static double cell_diameter = 1.0;
    public static double end_time = 3000;

    public void build(){

        Constants.defineConstant("COLLISION_SPRING_CONSTANT", collision_constant);
        Constants.defineConstant("DIVISION_OFFSET", division_offset);

        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        defineWorldSize(world_x, world_y, world_z);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(gravity_constant), new Brownian(brownian_constant), new Friction(friction_constant)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());
        defineBindingSite(new BindingSite("adhesin_wt"));
        defineBindingSite(new BindingSite("adhesin_csra"));
        defineBindingSite(new BindingSite("adhesin_pga"));
        defineInteraction(new SpecificInteraction("adhesion_wt_wt", "adhesin_wt", "adhesin_wt", new SpringMechanism(wt_wt_k)));
        defineInteraction(new SpecificInteraction("adhesion_csra_csra", "adhesin_csra", "adhesin_csra", new SpringMechanism(csra_csra_k)));
        defineInteraction(new SpecificInteraction("adhesion_pga_pga", "adhesin_pga", "adhesin_pga", new SpringMechanism(pga_pga_k)));
        defineInteraction(new SpecificInteraction("surface_adhesion_wt", "adhesin_wt", "environmental_structure", new SpringMechanism(wt_k)));
        defineInteraction(new SpecificInteraction("surface_adhesion_csra", "adhesin_csra", "environmental_structure", new SpringMechanism(csra_k)));
        defineInteraction(new SpecificInteraction("surface_adhesion_pga", "adhesin_pga", "environmental_structure", new SpringMechanism(pga_k)));
        defineCellBehaviour(new CellAdhesion("adhesin_wt"), "cell_adhesion", "aggregate_wt");
        defineCellBehaviour(new CellAdhesion("adhesin_csra"), "cell_adhesion", "aggregate_csra");
        defineCellBehaviour(new CellAdhesion("adhesin_pga"), "cell_adhesion", "aggregate_pga");
        defineCellBehaviour(new RunTumble(p_end_run, p_end_tumble), "run_tumble");
        defineCellBehaviour(new EPSProduction(0.15, 0.05, 1.0), "secreting_capsule");
        defineCellBehaviour(new RandomWalk(20), "random_walk");

        /** Define the states which describe pulser cell 'brain' **/
        States states = new States();
        states.setStatesId("states");
        states.add("SESSILE", false);

        /** Define the links between cell states and cell functionality **/
        Links links = new Links();
        links.add(new SurfaceSensor("cell_adhesion", "SESSILE"));
        links.add(new BiofilmSensor("cell_adhesion", "SESSILE"));
        links.add(new ParameterModifierWithGrowth("SESSILE", "cell_adhesion"));
      //  links.add(new StateToBehaviourLink("SESSILE", "secreting_capsule")); // module for cells secreting EPS (extracellular polymeric substances) modelled as spherical agents

        /** Define the cell behaviour modules to be composed with cell species template **/
        defineCellBehaviour(new CellNetwork<BooleanNetworkNode>(states, BooleanNetworkNode.class), "surface_sensor");

        /** Define growth/division modules **/
        defineCellBehaviour(new ConstantGrowth(0.06), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        defineMorphology(new CoccusMorphology(cell_diameter/2), "coccus");
        /** Define the cell species **/
        defineCellSpecies(new CellSpecies("wt", new Color(70, 220, 15, 175), states, links, "coccus", "growth", "mitosis", "random_walk", "aggregate_wt", "surface_sensor", "secreting_capsule"));
        defineCellSpecies(new CellSpecies("csra", new Color(84, 84, 216, 175), states, links, "coccus", "growth", "mitosis", "random_walk", "aggregate_csra", "surface_sensor", "secreting_capsule"));
        defineCellSpecies(new CellSpecies("pga", new Color(216, 58, 58, 50), states, links, "coccus", "growth", "mitosis", "random_walk", "aggregate_pga", "surface_sensor"));

        /** Define the initial population **/
        definePopulation(species_id, initial_population);

        /** Define the geometry imager (takes 3D snapshots for post-rendering **/
        defineExporter(new GeometryImageExporter(image_period), "geometry_image");

        /** Set up the bactostat (influx of bacteria into the domain) **/
        ArrayList<BacterialFlux> bacteria_flux = new ArrayList<>();
        bacteria_flux.add(new BacterialFlux(species_id, bactostat_flux));
        if(bactostat)
            defineDevice(new Bactostat(bacteria_flux, new EnvironmentInterface(Axis.Y, AxisFace.MAX)), "bactostat");

        /** Schedules and data collection/analysis **/
        defineSchedule(new ExportPeriodically(20), "periodic_export");
    }


    /** This prestep function writes this models parameters to file (simbiotics/data/Model23_BiofilmColonisation_params.txt)
     *  It also closes Simbiotics upon reaching the defined end time
     */
    int x = 0;
    public void prestep(){

        // write the parameter template only on the first iteration
        if(x++ == 0){
            try{
                ParameterTemplateGenerator.writeParameterTemplate(this);
            }catch(IllegalAccessException e){
                e.printStackTrace();
            }
        }

        // save and exit when the defined time has elapsed
        if(World.getInstance().getWorldTime() > end_time)
            Simbiotics.saveAndExit();
    }
}
