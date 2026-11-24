package simbiotics.examples.additionals;


import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.core.model.Model;
import simbiotics.core.boundaries.BoundaryData;
import simbiotics.utils.orientation.Axis;
import simbiotics.utils.orientation.AxisFace;
import simbiotics.library.interactions.SpecificInteraction;
import simbiotics.plugs.base.Links;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.base.States;
import simbiotics.visualisation.graphics.drawers.TwitchRunDrawer;
import simbiotics.library.behaviour.aggregation.CellAdhesion;
import simbiotics.library.behaviour.grn.cAMPGRN;
import simbiotics.library.behaviour.metabolism.ConstantGrowth;
import simbiotics.library.behaviour.metabolism.Mitosis;
import simbiotics.library.behaviour.motility.RunTumble;
import simbiotics.library.behaviour.motility._testing.Flagellar;
import simbiotics.library.behaviour.motility._testing.TwitchingMotility2D;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.morphologies.CoccusMorphology;
import simbiotics.library.initial_conditions.InitialPopulation;
import simbiotics.library.links.basic.BindBehaviourActivityToState;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;
import simbiotics.library.links.complex.SurfaceSensor;
import simbiotics.library.links.complex.ThresholdActivatorStateToState;
import simbiotics.library.boundaries.SolidBoundary;
import simbiotics.library.physics.forces.Collisions;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.physics.forces.Interactions;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.library.structures.Pair;

import java.awt.*;

/**
 * Created by jonny on 25/08/16.
 */
public class Model13_SurfaceColonisation extends Model {

    String results_dir = "/home/jonny/";
    double x = 60;
    double y = 5;
    double z = 60;
    double diameter = 1;

    public static void main(String[] args){
        initialise(Model13_SurfaceColonisation.class);
    }

    public void build(){

        SimbioticsConfig.max_nodes_per_pm = 15000;
        SimbioticsConfig.verlet_update = 0;
        Constants.defineConstant("DIVISION_OFFSET", 0.0);
        Constants.defineConstant("FLAGELLAR_FORCE_CONSTANT", 1.0);

        SolidBoundary y_boundary = new SolidBoundary(new BoundaryData(new Pair("structures", new String[]{"surface_structure"})));
        defineBoundary(Axis.Y, AxisFace.MIN, y_boundary);

        defineWorldSize(x, y, z);
        definePhysics(new StandardPhysics(new Interactions(), new Collisions(), new Friction(2.0), new Gravity(0.01)));
        defineCollisions(new StandardCollisions());
        defineDiffusion(new StandardDiffusion(0));
        defineBindingSite(new BindingSite("adhesin"));
        defineInteraction(new SpecificInteraction("interaction_1", new Pair("adhesin", "surface_structure"), new SpringMechanism(100, 50)));

        /** Define the states which describe cell 'brain' state **/
        States states = new States("cell_states");
        states.add("RUN_TUMBLE", false);
        states.add("TWITCHING", false);
        states.add("NO_FLAGELLAR", false);
        states.add("GROWN_FLAGELLAR", false);

        /** Define the links between cell states and cell behavours, 'brain' transitions **/
        Links links = new Links();
        links.add(new BindBehaviourActivityToState("flagellar", "GROWN_FLAGELLAR"));
        links.add(new SurfaceSensor("adhesion_a", "TWITCHING"));
        links.add(new BindStateToBehaviourActivity("TWITCHING", "cAMP_GRN"));
        links.add(new BindStateToBehaviourActivity("RUN_TUMBLE", "run_tumble"));
        links.add(new BindStateToBehaviourActivity("TWITCHING", "twitching"));
        links.add(new ThresholdActivatorStateToState("cAMP", 100, "NO_FLAGELLAR"));

        /** Define cell behaviours **/
        CellNetwork surface_sensor = new CellNetwork<>(states, BooleanNetworkNode.class);
        surface_sensor.addEdge("GROWN_FLAGELLAR", "ACTIVATES", "RUN_TUMBLE");
        surface_sensor.addEdge("NO_FLAGELLAR", "INHIBITS", "RUN_TUMBLE");
        surface_sensor.addEdge("TWITCHING", "INHIBITS", "RUN_TUMBLE");
        defineCellBehaviour(surface_sensor, "surface_sensor");
        CellAdhesion adhesion = new CellAdhesion("adhesin");
        defineCellBehaviour(adhesion, "adhesion_a");
        defineCellBehaviour(new RunTumble(0.35, 0.25), "run_tumble");
        defineCellBehaviour(new TwitchingMotility2D(0.6, 0.5, 0.0), "twitching");
        defineCellBehaviour(new Flagellar(20), "flagellar");
        defineCellBehaviour(new ConstantGrowth(0.05, 0.5), "growth");
        defineCellBehaviour(new Mitosis(), "mitosis");
        defineCellBehaviour(new cAMPGRN(), "cAMP_GRN");

        /** Define cell and population **/
        defineMorphology(new CoccusMorphology(0.5), "sphere");
        defineCellSpecies(new CellSpecies("sender", new Color(10, 150, 100, 100), states, links, "sphere", "growth", "adhesion_a", "surface_sensor", "mitosis", "cAMP_GRN", "run_tumble", "twitching", "flagellar"));
        defineInitialCondition(new InitialPopulation("sender", 1));

        defineDrawer(new TwitchRunDrawer());
    }

    int n = 0;
    public void prestep(){
        if(n++ == 0){
            this.saveToJSON("examples/models/13_colonisation.json");
        }
    }
}
