/*
Copyright (C) 2009 Frédéric Zubler, Rodney J. Douglas,
Dennis Göhlsdorf, Toby Weston, Andreas Hauri, Roman Bauer,
Sabina Pfister & Adrian M. Whatley.

This file is part of CX3D.

CX3D is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

CX3D is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with CX3D.  If not, see <http://www.gnu.org/licenses/>.
*/

/**
 * Cleaned by Andreas Hauri 01.06.2010
 */

package cx3dp.parallelization.ObjectHandler.commands;

import cx3dp.gui.simulation.OutD;
import cx3dp.parallelization.communication.ConnectionManager;
import cx3dp.parallelization.communication.Hosts;
import cx3dp.parallelization.communication.Response;
import cx3dp.parallelization.communication.ResponseMailbox;
import simbiotics.core.model.World;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

public abstract class AbstractComplexCommand<T> implements Command {


    private static final long serialVersionUID = 5569474964848997626L;
    transient protected String client;
    protected long mailboxID;

    public abstract boolean apply();

    public AbstractComplexCommand() {
        this.mailboxID = World.getInstance().getCommandCounter().incrementAndGet();
    }

    public boolean run() {
        return apply();
    }

    public void setClient(String client) {
        this.client = client;
    }

    public String getClient() {
        return this.client;
    }

    public long getResponseMailboxID() {
        return mailboxID;
    }

    protected void send(Response o) {
        try {
            o.setResponseMailbox(this.mailboxID);
            ConnectionManager.getSender(client).send(o);
        } catch (Exception e) {
            System.out.println("AbstractComplexCommand().send() : Error! Problem retrieving client from ConnectionManager.");
        }
    }


    public T remoteExecuteAnswer(String clientName) {
        try {
            return remoteExecuteAnswerException(clientName);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void remoteExecute(String clientName) {
        try {
            ConnectionManager.getSender(clientName).send(this);
        } catch (UnknownHostException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    public void remoteExecuteOnAllNeighbouringHosts() {

        try {
            for (String host : Hosts.getHosts()) {
                ConnectionManager.getSender(host).send(this);
            }
        } catch (UnknownHostException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    public T remoteExecuteAnswerException(String clientName) throws Exception {
        while (true) {
            try {
                ConnectionManager.getSender(clientName).send(this);
            } catch (UnknownHostException e) {
                e.printStackTrace();
            } catch (IOException e) {
                e.printStackTrace();
            } catch (ClassCastException e) {
                e.printStackTrace();
            }
            try {
                return ((Response<T>) ResponseMailbox.getResponse(getResponseMailboxID())).getResponse();
            } catch (TimeoutException e2) {
                OutD.println("timed out resending!");
            }

        }
    }

    public T remoteExecuteAnswerExceptionTimedOut(String clientName) throws Exception {
        while(true){
            try{
                ConnectionManager.getSender(clientName).send(this);
            } catch (UnknownHostException e) {
                System.out.println(e.getMessage() + " not connected retry");
            } catch (IOException e) {
                System.out.println(e.getMessage() + " not connected retry");
            } catch (ClassCastException e) {
                System.out.println(e.getMessage() + " not connected retry");
            }
            return ((Response<T>) ResponseMailbox.getResponseTimedout(getResponseMailboxID())).getResponse();

        }
    }


    @SuppressWarnings("unchecked")
    public void remoteExecuteAnswerAsyncException(String clientName) throws Exception {

        try {
            ConnectionManager.getSender(clientName).send(this);
        } catch (UnknownHostException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        } catch (ClassCastException e) {
            e.printStackTrace();
        }
    }

    public T ReadRemoteAnswerAsyncException() throws TimeoutException, Exception {
        return ((Response<T>) ResponseMailbox.getResponse(getResponseMailboxID())).getResponse();
    }


    public CommandType commandType() {
        return CommandType.complex;
    }

    public String toString() {
        if (this.client != null)
            return new String(this.getClass().getSimpleName() + super.toString());
        else
            return new String(this.getClass().getSimpleName() + ", originating from " + this.client + super.toString());

    }


}
