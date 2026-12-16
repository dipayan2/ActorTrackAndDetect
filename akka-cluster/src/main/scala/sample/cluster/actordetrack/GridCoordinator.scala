package sample.cluster.actordetrack

import akka.actor.typed.ActorRef
import akka.actor.typed.Behavior
import akka.actor.typed.scaladsl.Behaviors
import akka.actor.typed.receptionist.Receptionist

/**
 * Runs on the "DroneManager" cluster role. Waits for all drones in the grid to register
 * themselves (each under its own droneKey(id)), then wires up the same 2x2 neighbor
 * adjacency that the single-process DroneSystem used to build locally via context.spawn --
 * except these ActorRefs may now live on remote nodes.
 */
object GridCoordinator {

    val gridDim = 2
    val numDrones = gridDim * gridDim

    def apply(): Behavior[Receptionist.Listing] = Behaviors.setup { ctx =>
        val found = scala.collection.mutable.Map[Int, ActorRef[Event]]()
        var wired = false

        (0 until numDrones).foreach { id =>
            ctx.system.receptionist ! Receptionist.Subscribe(Drone.droneKey(id), ctx.self)
        }

        Behaviors.receiveMessage { listing =>
            (0 until numDrones).foreach { id =>
                Drone.droneKey(id).Listing.unapply(listing).foreach { refs =>
                    refs.headOption.foreach(ref => found(id) = ref)
                }
            }

            if (!wired && found.size == numDrones) {
                wired = true
                wireGrid(found.toMap, ctx.log.info(_))
            } else {
                ctx.log.info(s"[COORDINATOR] ${found.size}/$numDrones drones registered so far")
            }

            Behaviors.same
        }
    }

    private def wireGrid(drones: Map[Int, ActorRef[Event]], log: String => Unit): Unit = {
        log("=== All drones found, wiring grid neighbors across the cluster ===")

        for (row <- 0 until gridDim; col <- 0 until gridDim) {
            val droneId = row * gridDim + col
            val currentDrone = drones(droneId)

            for (nRow <- (row - 1) to (row + 1); nCol <- (col - 1) to (col + 1)) {
                if (nRow >= 0 && nRow < gridDim && nCol >= 0 && nCol < gridDim) {
                    val neighborId = nRow * gridDim + nCol
                    if (neighborId != droneId) {
                        currentDrone ! AddNeighbour(drones(neighborId), neighborId)
                    }
                }
            }
        }

        drones.values.foreach(_ ! GraphDone)
        log("=== Grid wired, GraphDone sent to all drones ===")
    }
}
