package sample.cluster.actordetrack

import akka.actor.typed.ActorSystem
import akka.actor.typed.Behavior
import akka.actor.typed.scaladsl.Behaviors
import com.typesafe.config.ConfigFactory

/**
 * Usage:
 *   App DroneManager <port>
 *   App Drone <id> <port>
 *
 * The grid layout (position per id, leader = id 0) mirrors the single-process
 * DroneSystem in detectandtrack, but each drone here is its own ActorSystem/process
 * that joins the Akka cluster and gets wired up remotely by GridCoordinator.
 */
object App {

  private object ManagerGuardian {
    def apply(): Behavior[Nothing] = Behaviors.setup[Nothing] { ctx =>
      ctx.spawn(GridCoordinator(), "coordinator")
      Behaviors.empty
    }
  }

  private object DroneGuardian {
    def apply(id: Int): Behavior[Nothing] = Behaviors.setup[Nothing] { ctx =>
      val row = id / GridCoordinator.gridDim
      val col = id % GridCoordinator.gridDim
      val xPos = 300 + col * 500
      val yPos = 300 + row * 500
      ctx.spawn(Drone(id, xpos = xPos, ypos = yPos, xrange = 30, yrange = 30, isLeader = id == 0), s"drone$id")
      Behaviors.empty
    }
  }

  def main(args: Array[String]): Unit = {
    args.toList match {
      case "DroneManager" :: port :: Nil =>
        startup("DroneManager", port.toInt, ManagerGuardian())
      case "Drone" :: id :: port :: Nil =>
        startup("Drone", port.toInt, DroneGuardian(id.toInt))
      case _ =>
        println("Usage: App DroneManager <port>  |  App Drone <id> <port>")
    }
  }

  private def startup(role: String, port: Int, guardian: Behavior[Nothing]): Unit = {
    val config = ConfigFactory
      .parseString(s"""
      akka.remote.artery.canonical.port=$port
      akka.cluster.roles = [$role]
      """)
      .withFallback(ConfigFactory.load("drone"))

    ActorSystem[Nothing](guardian, "ClusterSystem", config)
  }
}
