package simbiotics.library.models.biofilms;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.Links;
import simbiotics.plugs.base.States;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.eps.EPSProduction;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RandomWalk;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.links.complex.BiofilmSensor;
import simbiotics.library.links.complex.SurfaceSensor;
import simbiotics.library.boundaries.CyclicalBoundary;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.library.schedules.data_collection.ExportPeriodically;
import simbiotics.core.engine.Constants;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 09/09/17.
 */

public class BIOFILM_Model1 extends Model {
    public static void main(String[] args){
        Model.initialise(BIOFILM_Model1.class);
    }

    public void build(){

        SimbioticsConfig.profiling = false;
        SimbioticsConfig.parallel = true;
        SimbioticsConfig.max_nodes_per_pm = 5000;




        Constants.defineConstant("COLLISION_SPRING_CONSTANT", 20.0);
        Constants.defineConstant("DIVISION_OFFSET", 0.1);



        // define the world X and Z boundaries to be cyclical
        defineBoundary(Axis.X, new CyclicalBoundary());
        defineBoundary(Axis.Z, new CyclicalBoundary());

        //define the world Y boundaries to be solid, and the top substratum has a surface structure which interacts with species_a
        defineBoundary(Axis.Y, AxisFace.MIN, new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"environmental_structure"}))));

        defineWorldSize(92.1, 92.1, 92.1);
        definePhysics(new StandardPhysics(new Collisions(), new Interactions(), new Gravity(5.0), /*new Brownian(4.0),*/new Friction(2.0)));
        defineDiffusion(new StandardDiffusion(1));
        defineCollisions(new StandardCollisions());
        defineBindingSite(new BindingSite("adhesin_wt"));
        defineBindingSite(new BindingSite("adhesin_csrA"));
        defineBindingSite(new BindingSite("adhesin_pgaA"));
        defineInteraction(new SpecificInteraction("adhesion_wt_wt", "adhesin_wt", "adhesin_wt", new SpringMechanism(10)));
        defineInteraction(new SpecificInteraction("adhesion_csrA_csrA", "adhesin_csrA", "adhesin_csrA", new SpringMechanism(40)));
        defineInteraction(new SpecificInteraction("adhesion_pgaA_pgaA", "adhesin_pgaA", "adhesin_pgaA", new SpringMechanism(80)));
        defineInteraction(new SpecificInteraction("surface_adhesion_wt", "adhesin_wt", "environmental_structure", new SpringMechanism(10)));
        defineInteraction(new SpecificInteraction("surface_adhesion_csrA", "adhesin_csrA", "environmental_structure", new SpringMechanism(40)));
        defineInteraction(new SpecificInteraction("surface_adhesion_pgaA", "adhesin_pgaA", "environmental_structure", new SpringMechanism(80)));
        defineCellBehaviour(new CellAdhesion("adhesin_wt"), "adhesion", "aggregate_wt");
        defineCellBehaviour(new CellAdhesion("adhesin_csrA"), "adhesion", "aggregate_csrA");
        defineCellBehaviour(new CellAdhesion("adhesin_pgaA"), "adhesion", "aggregate_pgaA");
        defineCellBehaviour(new RunTumble(0.35, 0.25), "run_tumble");
        defineCellBehaviour(new EPSProduction(0.15, 0.05, 1.0), "secreting_capsule");
        defineCellBehaviour(new RandomWalk(20), "random_walk");

        /** Define the states which describe pulser cell 'brain' **/
        States states = new States();
        states.setStatesId("states");
        states.add("SESSILE", false);

        /** Define the links between cell states and cell functionality **/
        Links links = new Links();
        links.add(new SurfaceSensor("adhesion", "SESSILE"));
        links.add(new BiofilmSensor("adhesion", "SESSILE"));
        links.add(new ParameterModifierWithGrowth("SESSILE", "adhesion"));
      //  links.add(new StateToBehaviourLink("SESSILE", "secreting_capsule"));

        /** Define the cell behaviour modules to be composed with cell species template **/
        defineCellBehaviour(new CellNetwork<BooleanNetworkNode>(states, BooleanNetworkNode.class), "surface_sensor");

        /** Define growth/division modules **/
        defineCellBehaviour(new ConstantGrowth(0.02), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");

        /** Define the cell species **/
        defineCellSpecies(new CellSpecies("WT", new Color(70, 220, 15, 175), states, links, new Sphere(0.75), "growth", "mitosis", "random_walk", "aggregate_wt", "surface_sensor", "secreting_capsule"));
        defineCellSpecies(new CellSpecies("d_csrA", new Color(84, 84, 216, 175), states, links, new Sphere(0.75), "growth", "mitosis", "random_walk", "aggregate_csrA", "surface_sensor", "secreting_capsule"));
        defineCellSpecies(new CellSpecies("pgaA++", new Color(216, 58, 58, 50), states, links, new Sphere(0.75), "growth", "mitosis", "random_walk", "aggregate_pgaA", "surface_sensor"));

        /** Define the initial population **/
        definePopulation("pgaA++", 2);

        /** Schedules and data collection/analysis **/
        defineSchedule(new ExportPeriodically(20), "periodic_export");
    }
}
