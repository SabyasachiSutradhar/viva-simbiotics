package simbiotics.library.models._ding;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import simbiotics.plugs.base.Agent;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iEncoder;
import simbiotics.plugs.interfaces.iExporter;
import simbiotics.core.model.World;

/**
 * Created by jonny on 19/06/17.
 */
public class DingEncoder implements iEncoder {

    public void encode(iExporter exporter){
       /* exporter.println("world min:");
        exporter.print(String.valueOf(SimulationState.getLocal().min_boundary[0]));
        exporter.print(String.valueOf(SimulationState.getLocal().min_boundary[1]));
        exporter.println(String.valueOf(SimulationState.getLocal().min_boundary[2]));
        exporter.println("world max:");
        exporter.print(String.valueOf(SimulationState.getLocal().max_boundary[0]));
        exporter.print(String.valueOf(SimulationState.getLocal().max_boundary[1]));
        exporter.println(String.valueOf(SimulationState.getLocal().max_boundary[2]));
        exporter.println();*/
        exporter.print("agent_type");
        exporter.print("cell_type");
        exporter.print("x");
        exporter.print("y");
        exporter.print("z");
        exporter.println("radius");

        ThreadHandler.setPause(true);

        for(Agent agent: World.getInstance().getAgents()){
            String agent_type = agent.getType();
            String species = "";
            exporter.print(agent_type);

            if(agent_type.equals("cell")){
                iAgent cell = (iAgent)agent;
                species = cell.getAgentType();
            }else if(agent_type.equals("eps")){
                species = "eps";
            }

            double[] position = agent.getBody().getMassLocation();
            double radius = agent.getBody().getRadius();

            exporter.print(species);
            exporter.print(String.valueOf(position[0]));
            exporter.print(String.valueOf(position[1]));
            exporter.print(String.valueOf(position[2]));
            exporter.println(String.valueOf(radius));
        }

        ThreadHandler.setPause(false);
    }
}
