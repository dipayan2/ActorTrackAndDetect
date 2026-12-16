package sample.cluster.actordetrack

import akka.actor.typed.ActorRef

trait Event

trait GraphCreate extends Event
case class AddNeighbour(neighbour: ActorRef[GraphCreate], id: Int) extends GraphCreate
case object GraphDone extends GraphCreate
