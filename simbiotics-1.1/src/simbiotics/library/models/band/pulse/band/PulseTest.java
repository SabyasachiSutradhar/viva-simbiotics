/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package simbiotics.library.models.band.pulse.band;

import simbiotics.library.chemistry.Chemical;
import simbiotics.core.model.Model;
import simbiotics.plugs.base.States;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.library.behaviour.membrane.Secretor;
import simbiotics.library.behaviour.membrane.Sensor;
import simbiotics.library.behaviour.network.CellNetwork;
import simbiotics.library.behaviour.reporter.GFP;
import simbiotics.library.links.basic.BindStateToBehaviourActivity;
import simbiotics.library.links.complex.SensorActivation;
import simbiotics.plugs.base.Links;
import simbiotics.library.geometry.Sphere;
import simbiotics.library.physics.systems.collisions.StandardCollisions;
import simbiotics.library.physics.systems.diffusion.StandardDiffusion;
import simbiotics.library.physics.systems.physics.StandardPhysics;
import simbiotics.core.engine.Constants;
import simbiotics.utils.logic.network.Transitions;
import simbiotics.utils.logic.network.BooleanNetworkNode;
import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.plugs.base.CellSpecies;

import java.awt.*;
import java.util.ArrayList;

/**
 * Created by jonny on 14/07/15.
 */
public class PulseTest extends Model {
    public static void main(String[] args){
        initialise(PulseTest.class);
    }

    double ahl_lower_threshold = 0.1; //0.01
    double ahl_upper_threshold = 10.0; //0.2
    double ahl_diffusion_rate = 40; //40
    double ahl_degradation_rate = 0;
    double ahl_secretion_rate = 200; //200
    double sampler_range = 100;
    int sender_thickness = 6;

    double diameter = 2;
    double world_x = 52;
    double world_y = 10;
    double world_z = 15;
    double interval_x = 0;
    double interval_z = 0;
    double offset_x = 0;
    double offset_z = 0;
    int num_of_sender_rows = 6;
    int run_delay = 1000;

    double time_step = 0.01;

    public void build(){

        SimbioticsConfig.profiling = false;
        Constants.defineConstant("TIME_STEP", time_step);
         

        World.getInstance().defineCellColour("sender", new Color(85, 130, 220, 110));
        World.getInstance().defineCellColour("pulser", new Color(218, 97, 220, 110));

        /** Define the world dimensions **/
        defineWorldSize(world_x, world_y, world_z);

        /** Define the properties of the world **/
        definePhysics(new StandardPhysics());
        defineDiffusion(new StandardDiffusion(3));
        defineCollisions(new StandardCollisions());
        defineChemicalSpecies(new Chemical("ahl", ahl_diffusion_rate, ahl_degradation_rate, new Color(221, 159, 95, 150)));

        /** Define the states which describe pulser cell 'brain' **/
        States states = new States();
        states.add("AHL_LOWER_THRESHOLD", false);
        states.add("AHL_UPPER_THRESHOLD", false);
        states.add("LUXR");
        states.add("CI", false);
        states.add("GFP", false);

        /** Define the transitions between states **/
        Transitions transitions = new Transitions();
        transitions.add("LUXR", "ACTIVATES", "GFP");
        transitions.add("AHL_LOWER_THRESHOLD", "ACTIVATES", "GFP");
        transitions.add("AHL_UPPER_THRESHOLD", "ACTIVATES", "CI");
        transitions.add("CI", "INHIBITS", "GFP");

        /** Define the links between cell states and cell functionality **/
        Links links = new Links();
        links.add(new SensorActivation("ahl_sensor", ahl_lower_threshold, "AHL_LOWER_THRESHOLD"));
        links.add(new SensorActivation("ahl_sensor", ahl_upper_threshold, "AHL_UPPER_THRESHOLD"));
        links.add(new BindStateToBehaviourActivity("GFP", "gfp"));
        links.add(new BindStateToBehaviourActivity("GFP", "ahl_pulser_secretor"));

        /** Define the cell behaviour modules to be composed with cell species template **/
        defineCellBehaviour(new CellNetwork<BooleanNetworkNode>(states, transitions, BooleanNetworkNode.class), "pulser");
        defineCellBehaviour(new Secretor("ahl", ahl_secretion_rate), "ahl_sender_secretor");
        defineCellBehaviour(new Secretor("ahl", ahl_secretion_rate * 4, false), "ahl_pulser_secretor");
        defineCellBehaviour(new Sensor("ahl"), "ahl_sensor");
        defineCellBehaviour(new GFP(), "gfp");

        /** Define the cell species **/
        defineCellSpecies(new CellSpecies("sender", new Color(67, 120, 220, 225), new Sphere(diameter), "ahl_sender_secretor"));
        defineCellSpecies(new CellSpecies("pulser", new Color(216, 58, 58, 175), states, links, new Sphere(diameter), "ahl_sensor", "ahl_pulser_secretor", "pulser", "gfp"));

        defineCellAtPosition("sender", new double[]{-49, -9, 0});
        defineCellAtPosition("sender", new double[]{-49, -9, 5});
        defineCellAtPosition("sender", new double[]{-49, -9, 10});
        defineCellAtPosition("sender", new double[]{-49, -9, 15});
        defineCellAtPosition("sender", new double[]{-49, -9, -5});
        defineCellAtPosition("sender", new double[]{-49, -9, -10});
        defineCellAtPosition("sender", new double[]{-49, -9, -15});


        defineCellAtPosition("pulser", new double[]{-45, -9, 0});
        defineCellAtPosition("pulser", new double[]{-40, -9, 0});
        defineCellAtPosition("pulser", new double[]{-35, -9, 0});
        defineCellAtPosition("pulser", new double[]{-30, -9, 0});
        defineCellAtPosition("pulser", new double[]{-25, -9, 0});
        defineCellAtPosition("pulser", new double[]{-20, -9, 0});
        defineCellAtPosition("pulser", new double[]{-15, -9, 0});
        defineCellAtPosition("pulser", new double[]{-10, -9, 0});

        defineIntervalsSmaller();
        /** Define the cell initial population (positions) **/
        //defineIntervals();
        //defineCells();
        //defineIntervalsRadii();

  /*      double[] senders_a = new double[]{150, (-world_y + diameter / 2), 150};
        double[] senders_b = new double[]{-150, (-world_y + diameter / 2), -150};

        defineIntervalsSmaller();
        defineSendersAtCircular(senders_a[0], senders_a[2], sender_thickness);
        defineSendersAtCircular(senders_b[0], senders_b[2], sender_thickness);
        definePulsers();

        // sampler a
        SubstanceSampler sampler_a = new SubstanceSampler(sampler_range); //distance (min of world_x and world_z), resolution (max of grid cell size on x and z)
        sampler_a.sampleAxes(Axis.X);
        sampler_a.setCentrePoint(senders_a);
        installDevice(sampler_a, "substance_sampler_a");
        installExporter(new MicrosensorExporter("/home/jonny/", "substance_sampler_a", "ahl", 0.01), "substance_exporter_a");

        // sampler b
        SubstanceSampler sampler_b = new SubstanceSampler(sampler_range); //distance (min of world_x and world_z), resolution (max of grid cell size on x and z)
        sampler_b.sampleAxes(Axis.X);
        sampler_b.setCentrePoint(senders_b);
        installDevice(sampler_b, "substance_sampler_b");
        installExporter(new MicrosensorExporter("/home/jonny/", "substance_sampler_b", "ahl", 0.01), "substance_exporter_b");*/
    }

    public void defineIntervals(){
        interval_x = World.getInstance().getGridCellSize(Axis.X);
        interval_z = World.getInstance().getGridCellSize(Axis.Z);
    }

    public void defineIntervalsSmaller(){
        interval_x = World.getInstance().getGridCellSize(Axis.X);
        interval_z = World.getInstance().getGridCellSize(Axis.Z);
        offset_x = World.getInstance().getGridCellSize(Axis.X)/2;
        offset_z = World.getInstance().getGridCellSize(Axis.Z)/2;
        interval_x /= 2;
        interval_z /= 2;
    }

    public void defineIntervalsRadii(){
        interval_x = diameter * 2;
        interval_z = diameter * 2;
    }

    public void defineCells(){
        double y_pos = -world_y + diameter/2;
        defineCellAtPosition("sender", new double[]{0.0, y_pos, 0.0});
        defineCellAtPosition("pulser", new double[]{-100.0, y_pos, 0.0});
        defineCellAtPosition("pulser", new double[]{100.0, y_pos, 0.0});
        defineCellAtPosition("pulser", new double[]{0.0, y_pos, 100.0});
        defineCellAtPosition("pulser", new double[]{0.0, y_pos, -100.0});
        defineCellAtPosition("pulser", new double[]{60.0, y_pos, -60.0});
        defineCellAtPosition("pulser", new double[]{-60.0, y_pos, -60.0});
        defineCellAtPosition("pulser", new double[]{60.0, y_pos, 60.0});
        defineCellAtPosition("pulser", new double[]{-60.0, y_pos, 60.0});
    }

    double[] sender_min,
             sender_max;

    ArrayList<double[]> sender_positions = new ArrayList<>();

    public boolean isASenderPosition(double[] position){
        for(double[] sender_position : sender_positions)
            if(position[0] == sender_position[0] && position[1] == sender_position[1] && position[2] == sender_position[2])
                return true;
        return false;
    }

    public boolean isSenderPosition(double[] position){
        if(position[0] >= sender_min[0] && position[0] <= sender_max[0])
            if(position[2] >= sender_min[1] && position[2] <= sender_max[1])
                return true;
        return false;
    }

    public void defineSenders(){
        double x = -(offset_x/2) - ((num_of_sender_rows/2) * interval_x);
        double z = -(offset_z/2) - ((num_of_sender_rows/2) * interval_z);
        double y = -world_y + diameter/2;

        sender_min = new double[]{x, z};
        sender_max = new double[]{x + (num_of_sender_rows * interval_x) - interval_x, z + (num_of_sender_rows * interval_z) - interval_z};

        for(double i = 0; i < num_of_sender_rows; i++)
            for(double j = 0; j < num_of_sender_rows; j++){
                double[] position = new double[]{x + (i * interval_x), y, z + (j * interval_z)};
                sender_positions.add(position);
                defineCellAtPosition("sender", position);
            }
    }

    public void defineSendersAt(double center_x, double center_z, int thickness){
        double x = center_x - (offset_x/2) - ((thickness/2) * interval_x);
        double z = center_z - (offset_z/2) - ((thickness/2) * interval_z);
        double y = -world_y + diameter/2;

        sender_min = new double[]{x, z};
        sender_max = new double[]{x + (thickness * interval_x) - interval_x, z + (thickness * interval_z) - interval_z};

        for(double i = 0; i < thickness; i++)
            for(double j = 0; j < thickness; j++){
                double[] position = new double[]{x + (i * interval_x), y, z + (j * interval_z)};
                sender_positions.add(position);
                defineCellAtPosition("sender", position);
            }
    }

    public void defineSendersAtCircular(double center_x, double center_z, int thickness){
        double x = center_x - (offset_x/2) - ((thickness/2) * interval_x);
        double z = center_z - (offset_z/2) - ((thickness/2) * interval_z);
        double y = -world_y + diameter/2;

        sender_min = new double[]{x, z};
        sender_max = new double[]{x + (thickness * interval_x) - interval_x, z + (thickness * interval_z) - interval_z};

        int clipper = 0;

        for(double i = 0; i < thickness; i++){
            clipper++;
            boolean clip = false;
            if(clipper == 1) clip = true;
            if(clipper == thickness) clip = true;

            int clipper_inner = 0;

            for(double j = 0; j < thickness; j++){
                clipper_inner++;
                if(clip){
                    if(clipper_inner == 1) continue;
                    if(clipper_inner == thickness) continue;
                }

                double[] position = new double[]{x + (i * interval_x), y, z + (j * interval_z)};
                sender_positions.add(position);
                defineCellAtPosition("sender", position);
            }
        }
    }

    public void definePulsers(){
        int x_factor = (int)(world_x / interval_x);
        int z_factor = (int)(world_z / interval_z);
        double start_x = -((x_factor - 1)* interval_x) - offset_x / 2;
        double start_z = -((z_factor - 1) * interval_z) - offset_z / 2;


        double y = -world_y + diameter/2;
        for(double z = start_z; z < world_z; z += interval_z)
            for(double x = start_x; x < world_x; x += interval_x){
                if(isASenderPosition(new double[]{x, y, z})) continue;
                defineCellAtPosition("pulser", new double[]{x, y, z});
            }
    }

    int n = 0; public void poststep(){
        if(n++ == 1) World.pause(run_delay);
    }
}
