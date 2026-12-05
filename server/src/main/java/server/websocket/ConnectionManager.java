package server.websocket;

import com.google.gson.Gson;
import org.eclipse.jetty.websocket.api.Session;
//import webSocketMessages.Notification;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ConnectionManager
{
    public final ConcurrentHashMap<Integer, List<Session>> connections = new ConcurrentHashMap<>();

    public void add(Integer gameID, Session session)
    {
        connections.computeIfAbsent(gameID, i -> new ArrayList<>()).add(session);
    }

    public void remove(Integer gameID, Session session)
    {
        if(gameID!=null)
        {
            connections.remove(gameID);
        }
        else
        {
            for(List<Session> listSession : connections.values())
            {
                listSession.remove(session);
            }
        }
    }

    public void broadcast(Integer gameID, Session excludeSession /*,Notification notification*/) throws IOException
    {
        String msg = "Hello I am a broadcast";//notification.toString();
        //var connection = connections.get(gameID); // This will need a deep copy later if I want to remove stuff in the loop
        for(Session c : connections.get(gameID))//pulls out the sessions from the arrayList
        {
            if(c.isOpen())
            {
                if(!c.equals(excludeSession))   //this stops a broadcast from going to the Root client.
                {
                    c.getRemote().sendString(new Gson().toJson(msg));
                }
            }
            /*else
            {
                connection.remove(c); //This is here to possibly try for later, not sure if its a good idea yet
            }*/
        }
    }
}
