/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.band.pulse;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Secretor;
import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.behaviour.reporter.GFP;
import simbiotics.library.devices.chemicals.SubstanceSampler;
import simbiotics.library.exporters.chemicals.MicrosensorExporter;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;
import simbiotics.library.links.basic.StateStateLink;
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
import simbiotics.plugs.base.CellSpecies;
import simbiotics.core.engine.SimbioticsConfig;

import java.awt.*;

/**
 * Created by jonny on 14/07/15.
 */
public class PulseModelAmplifier extends Model {
    public static void main(String[] args){
        initialise(PulseModelAmplifier.class);
    }

    double ahl_lower_threshold = 0.01;
    double ahl_upper_threshold = 0.08;
    double ahl_diffusion_rate = 25;
    double ahl_degradation_rate = 0;
    double ahl_secretion_rate = 150;
    double ci_delay = 4;

    double diameter = 2;
    double world_x = 200;
    double world_y = 20;
    double world_z = 50;
    double interval = diameter * 5;
    int num_of_sender_rows = 3;
    int run_delay = 1000;

    double time_step = 0.01;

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
        states.add("AHL", false);
        states.add("LUXR");
        states.add("CI", false);
        states.add("GFP", false);

        /** Define the transitions between states **/
        Transitions transitions = new Transitions();
        transitions.add("LUXR", "ACTIVATES", "GFP");
        transitions.add("AHL", "ACTIVATES", "GFP");
        transitions.add("CI", "INHIBITS", "GFP");

        /** Define the links between cell states and cell functionality **/
        Links links = new Links();
        links.add(new SensorActivation("ahl_sensor", ahl_lower_threshold, "AHL"));
        links.add(new BindStateToBehaviourActivity("GFP", "gfp"));
        //links.add(new StateToBehaviourLink("GFP", "ahl_secretor_off"));
        links.add(new StateStateLink("CI", ci_delay, "AHL"));

        /** Define the cell behaviour modules to be composed with cell species template **/
        defineCellBehaviour(new CellNetwork<BooleanNetworkNode>(states, transitions, BooleanNetworkNode.class), "pulser");
        defineCellBehaviour(new Secretor("ahl", ahl_secretion_rate), "ahl_secretor");
        defineCellBehaviour(new Secretor("ahl", ahl_secretion_rate / 5, false), "ahl_secretor_off");
        defineCellBehaviour(new Sensor("ahl"), "ahl_sensor");
        defineCellBehaviour(new GFP(), "gfp");

        /** Define the cell species **/
        defineCellSpecies(new CellSpecies("sender", new Color(67, 120, 220, 225), new Sphere(diameter), "ahl_secretor"));
        defineCellSpecies(new CellSpecies("pulser", new Color(216, 58, 58, 175), states, links, new Sphere(diameter), "ahl_sensor", "ahl_secretor_off", "pulser", "gfp"));

        /** Define the cell initial population (positions) **/
        defineSenders();
        definePulsers();

        /** Define exporter **/
        SubstanceSampler sampler = new SubstanceSampler(400, 25);
        sampler.sampleAxes(Axis.X);
        sampler.setCentrePoint(new double[]{-world_x+1, -world_y+1, 0});
        defineDevice(sampler, "substance_sampler");
        defineExporter(new MicrosensorExporter("substance_sampler", "ahl", 0.001), "substance_exporter");
    }

    public void defineSenders(){
        double x = -world_x;
        double y = -world_y + diameter/2;
        for(double i = 1; i <= num_of_sender_rows; i++)
            for(double z = -world_z+interval; z < world_z; z += interval)
                defineCellAtPosition("sender", new double[]{x+(i*interval), y, z});
    }

    public void definePulsers(){
        double y = -world_y + diameter/2;
        for(double z = -world_z+interval; z < world_z; z += interval)
            for(double x = -world_x+(num_of_sender_rows*interval)+interval; x < world_x; x += interval)
                defineCellAtPosition("pulser", new double[]{x, y, z});
    }

    int n = 0;
    public void poststep(){
        if(n++ == 1) World.pause(run_delay);
    }
}
