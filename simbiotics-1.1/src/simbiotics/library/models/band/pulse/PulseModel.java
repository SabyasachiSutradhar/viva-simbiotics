/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.band.pulse;

import simbiotics.plugs.base.States;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Secretor;
import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.behaviour.reporter.GFP;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;
import simbiotics.library.links.complex.SensorActivation;
import simbiotics.plugs.base.Links;
import simbiotics.library.physics.forces.Brownian;
import simbiotics.library.physics.forces.Friction;
import simbiotics.library.physics.forces.Gravity;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.diffusion.EfficientDiffusionOld;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.logic.network.Transitions;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class PulseModel extends Model {
    public static void main(String[] args){
        initialise(PulseModel.class);
    }

    double ahl_lower_threshold = 0.01;
    double ahl_upper_threshold = 0.08;
    double ahl_diffusion_rate = 1500;
    double ahl_degradation_rate = 0;
    double ahl_secretion_rate = 1500;

    double diameter = 2;
    double world_x = 200;
    double world_y = 20;
    double world_z = 200;
    double interval = diameter * 5;
    int num_of_sender_rows = 3;
    int run_delay = 1000;

    double time_step = 0.001;

    public void build(){

        SimbioticsConfig.profiling = false;
        Constants.defineConstant("TIME_STEP", time_step);
         

        /** Define the world dimensions **/
        defineWorldSize(world_x, world_y, world_z);

        /** Define the properties of the world **/
        definePhysics(new StandardPhysics(new Gravity(0), new Brownian(0), new Friction(10)));
        defineDiffusion(new EfficientDiffusionOld(4));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("ahl", ahl_diffusion_rate, ahl_degradation_rate, new Color(221, 159, 95, 150)));

        /** Define the states which describe pulser cell 'brain' **/
        States states = new States();
        states.add("AHL_LOWER_THRESHOLD", false);
        states.add("AHL_UPPER_THRESHOLD", false);
        states.add("LUXR");
        states.add("CI");
        states.add("GFP", false);

        /** Define the transitions between states **/
        Transitions transitions = new Transitions();
        transitions.add("LUXR", "ACTIVATES", "CI");
        transitions.add("LUXR", "ACTIVATES", "GFP");
        transitions.add("AHL_LOWER_THRESHOLD", "ACTIVATES", "GFP");
        transitions.add("AHL_UPPER_THRESHOLD", "ACTIVATES", "CI");
        transitions.add("CI", "INHIBITS", "GFP");

        /** Define the links between cell states and cell functionality **/
        Links links = new Links();
        links.add(new SensorActivation("ahl_sensor", ahl_lower_threshold, "AHL_LOWER_THRESHOLD"));
        links.add(new SensorActivation("ahl_sensor", ahl_upper_threshold, "AHL_UPPER_THRESHOLD"));
        links.add(new BindStateToBehaviourActivity("gfp", "GFP"));

        /** Define the cell behaviour modules to be composed with cell species template **/
        defineCellBehaviour(new CellNetwork<BooleanNetworkNode>(states, transitions, BooleanNetworkNode.class), "pulser");
        defineCellBehaviour(new Secretor("ahl", ahl_secretion_rate), "ahl_secretor");
        defineCellBehaviour(new Sensor("ahl"), "ahl_sensor");
        defineCellBehaviour(new GFP(), "gfp");

        /** Define the cell species **/
        defineCellSpecies(new CellSpecies("sender", new Color(67, 120, 220, 225), new Sphere(diameter), "ahl_secretor"));
        defineCellSpecies(new CellSpecies("pulser", new Color(216, 58, 58, 175), states, links, new Sphere(diameter), "ahl_sensor", "pulser", "gfp"));

        /** Define the cell initial population (positions) **/
        defineSenders();
       // definePulsers();
    }

    public void defineSenders(){
        double x = -world_x/2;
        double y = (-world_y/2) + diameter / 2;
        for(double i = 1; i <= num_of_sender_rows; i++)
            for(double z = -(world_z/2)+interval; z < (world_z/2); z += interval)
                defineCellAtPosition("sender", new double[]{x+(i*interval), y, z});
    }

    public void definePulsers(){
        double y = -world_y + diameter / 2;
        for(double z = -world_z+interval; z < world_z; z += interval)
            for(double x = -world_x+(num_of_sender_rows*interval)+interval; x < world_x; x += interval)
                defineCellAtPosition("pulser", new double[]{x, y, z});
    }

    int n = 0;
    public void poststep(){
        if(n++ == 1) World.pause(run_delay);
    }
}
