package simbiotics.visualisation.renderer.basic;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import cx3dp.simulation.SimulationState;
import simbiotics.plugs.base.Agent;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iEncoder;
import simbiotics.plugs.interfaces.iExporter;
import simbiotics.core.model.World;

import java.awt.*;

/**
 * Created by jonny on 19/06/17.
 */
public class GeometryEncoder implements iEncoder {

    public void encode(iExporter exporter){
        exporter.println("world min:");
        exporter.print(String.valueOf(SimulationState.getLocal().min_boundary[0]));
        exporter.print(String.valueOf(SimulationState.getLocal().min_boundary[1]));
        exporter.println(String.valueOf(SimulationState.getLocal().min_boundary[2]));
        exporter.println("world max:");
        exporter.print(String.valueOf(SimulationState.getLocal().max_boundary[0]));
        exporter.print(String.valueOf(SimulationState.getLocal().max_boundary[1]));
        exporter.println(String.valueOf(SimulationState.getLocal().max_boundary[2]));
        exporter.println();
        exporter.print("geometry_type");
        exporter.print("geometry_id");
        exporter.print("agent_type");
        exporter.print("agent_id");
        exporter.print("cell_type");
        exporter.print("body_type");
        exporter.print("body_class");
        exporter.print("x");
        exporter.print("y");
        exporter.print("z");
        exporter.print("radius");
        exporter.print("r");
        exporter.print("g");
        exporter.print("b");
        exporter.print("a");
        exporter.print("pressure");
        exporter.print("neighbours");
        exporter.print("mass");
        exporter.println("bonds");

        ThreadHandler.setPause(true);

        for(Geometry geometry: World.getInstance().getGeometryList()){
            String geometry_type = geometry.getType();
            long geometry_id = geometry.getId();
            Agent agent = geometry.getAgent();
            String agent_type = agent.getType();
            String species = "";

            if(agent_type.equals("cell")){
                iAgent cell = (iAgent)agent;
                species = cell.getAgentType();
            }else if(agent_type.equals("eps")){
                species = "eps";
            }

            double[] position = geometry.getMassLocation();
            double radius = agent.getBody().getRadius();
            Color color = agent.getBody().getColor();

            exporter.print(geometry_type);
            exporter.print(String.valueOf(geometry_id));
            exporter.print(agent_type);
            exporter.print(String.valueOf(agent.getID()));
            exporter.print(species);
            exporter.print(agent.getBody().getBodyType());
            exporter.print(agent.getBody().getClass().getSimpleName());
            exporter.print(String.valueOf(position[0]));
            exporter.print(String.valueOf(position[1]));
            exporter.print(String.valueOf(position[2]));
            exporter.print(String.valueOf(radius));
            exporter.print(String.valueOf(color.getRed()));
            exporter.print(String.valueOf(color.getGreen()));
            exporter.print(String.valueOf(color.getBlue()));
            exporter.print(String.valueOf(color.getAlpha()));
            exporter.print(String.valueOf(geometry.getPressure()));
            exporter.print(String.valueOf(geometry.getNeighboringPhysicalNodes().size()));
            exporter.print(String.valueOf(geometry.getMass()));
            exporter.println(String.valueOf(geometry.getPhysicalBonds().size()));
        }

        ThreadHandler.setPause(false);
    }
}
